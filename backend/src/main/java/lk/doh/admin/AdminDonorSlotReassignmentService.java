package lk.doh.admin;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lk.doh.admin.AdminDonorDetailResponse.SlotAuditEntry;
import lk.doh.config.RegistrationProperties;
import lk.doh.entity.AdminUser;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.DonorSlotReassignmentAudit;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.NotificationType;
import lk.doh.entity.QrTicket;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.exception.EventNotConfiguredException;
import lk.doh.repository.AdminUserRepository;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.DonorSlotReassignmentAuditRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Executes deadlock-safe, transactional manual donor slot reassignments and records immutable
 * admin audit entries without mutating QR tickets or triggering automatic notifications.
 */
@Service
public class AdminDonorSlotReassignmentService {

    private static final Set<NotificationType> APPOINTMENT_NOTIFICATION_TYPES = EnumSet.of(
        NotificationType.REGISTRATION_CONFIRMATION,
        NotificationType.TIME_SLOT_ASSIGNED,
        NotificationType.TIME_SLOT_CHANGED,
        NotificationType.EVENT_DETAILS_UPDATED,
        NotificationType.APPOINTMENT_CONFIRMED
    );

    private static final Set<NotificationType> SUPERSEDED_JOB_TYPES = EnumSet.of(
        NotificationType.REGISTRATION_CONFIRMATION,
        NotificationType.TIME_SLOT_ASSIGNED,
        NotificationType.TIME_SLOT_CHANGED,
        NotificationType.EVENT_DETAILS_UPDATED,
        NotificationType.APPOINTMENT_CONFIRMED,
        NotificationType.DONATION_REMINDER
    );

    private final EventConfigRepository eventConfigRepository;
    private final DonorRegistrationRepository donorRegistrationRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final QrTicketRepository qrTicketRepository;
    private final NotificationJobRepository notificationJobRepository;
    private final DonorSlotReassignmentAuditRepository auditRepository;
    private final AdminUserRepository adminUserRepository;
    private final RegistrationProperties registrationProperties;

    public AdminDonorSlotReassignmentService(
        EventConfigRepository eventConfigRepository,
        DonorRegistrationRepository donorRegistrationRepository,
        TimeSlotRepository timeSlotRepository,
        QrTicketRepository qrTicketRepository,
        NotificationJobRepository notificationJobRepository,
        DonorSlotReassignmentAuditRepository auditRepository,
        AdminUserRepository adminUserRepository,
        RegistrationProperties registrationProperties
    ) {
        this.eventConfigRepository = eventConfigRepository;
        this.donorRegistrationRepository = donorRegistrationRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.qrTicketRepository = qrTicketRepository;
        this.notificationJobRepository = notificationJobRepository;
        this.auditRepository = auditRepository;
        this.adminUserRepository = adminUserRepository;
        this.registrationProperties = registrationProperties;
    }

    @Transactional
    public ReassignDonorSlotResponse reassignDonorSlot(
        UUID registrationId,
        ReassignDonorSlotRequest request
    ) {
        EventConfig event = requireActiveEvent();
        if (event.getScheduleStatus() != EventScheduleStatus.CONFIRMED) {
            throw new SlotOperationException(
                HttpStatus.CONFLICT,
                "SCHEDULE_NOT_CONFIRMED",
                "Confirm the event schedule before reassigning donor time slots."
            );
        }

        // 1. Lock donor registration first
        DonorRegistration donor = donorRegistrationRepository
            .findByIdForUpdate(registrationId)
            .filter(found -> found.getEvent().getId().equals(event.getId()) && !found.isDeleted())
            .orElseThrow(
                () ->
                    new DonorNotFoundException(
                        "Donor registration was not found for this campaign."
                    )
            );

        if (donor.getStatus() == RegistrationStatus.CANCELLED) {
            throw new SlotOperationException(
                HttpStatus.CONFLICT,
                "DONOR_CANCELLED",
                "Cannot change the time slot of a cancelled registration."
            );
        }
        if (donor.getStatus() == RegistrationStatus.CHECKED_IN) {
            throw new SlotOperationException(
                HttpStatus.CONFLICT,
                "DONOR_ALREADY_CHECKED_IN",
                "Cannot reassign time slot after donor check-in has been completed."
            );
        }

        QrTicket ticket = qrTicketRepository.findByDonorRegistrationId(donor.getId()).orElse(null);
        if (ticket != null && ticket.getStatus() == TicketStatus.CHECKED_IN) {
            throw new SlotOperationException(
                HttpStatus.CONFLICT,
                "DONOR_ALREADY_CHECKED_IN",
                "Cannot reassign time slot because this donor's QR ticket is already checked in."
            );
        }
        if (
            ticket != null
                && (ticket.getStatus() == TicketStatus.REVOKED
                    || ticket.getStatus() == TicketStatus.EXPIRED)
        ) {
            throw new SlotOperationException(
                HttpStatus.CONFLICT,
                "TICKET_INACTIVE",
                "Cannot reassign time slot when donor's QR ticket is revoked or expired."
            );
        }

        TimeSlot currentSlot = donor.getTimeSlot();
        if (currentSlot == null) {
            throw new SlotOperationException(
                HttpStatus.CONFLICT,
                "NO_CURRENT_SLOT",
                "Donor does not currently hold an assigned time slot. Use batch or initial slot assignment instead."
            );
        }

        UUID sourceSlotId = currentSlot.getId();
        UUID destSlotId = request.newSlotId();
        if (sourceSlotId.equals(destSlotId)) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "SAME_SLOT_SELECTED",
                "Please choose a different destination time slot than the donor's current slot."
            );
        }

        // 2. Lock source & destination slots in chronological order matching RegistrationService
        //    (startTime ASC, endTime ASC, id ASC) to prevent lock-order inversion deadlocks.
        List<TimeSlot> lockedPair = timeSlotRepository.findByIdInOrderByChronologyForUpdate(
            List.of(sourceSlotId, destSlotId)
        );
        TimeSlot lockedSource = lockedPair
            .stream()
            .filter(s -> s.getId().equals(sourceSlotId))
            .findFirst()
            .orElseThrow(
                () ->
                    new SlotOperationException(
                        HttpStatus.NOT_FOUND,
                        "SLOT_NOT_FOUND",
                        "Source time slot was not found."
                    )
            );
        TimeSlot lockedDest = lockedPair
            .stream()
            .filter(s -> s.getId().equals(destSlotId))
            .findFirst()
            .orElseThrow(
                () ->
                    new SlotOperationException(
                        HttpStatus.NOT_FOUND,
                        "SLOT_NOT_FOUND",
                        "Requested destination time slot does not exist."
                    )
            );

        // 3. Validate destination belongs to same event, is active, and has capacity
        if (!lockedDest.getEvent().getId().equals(event.getId())) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "SLOT_EVENT_MISMATCH",
                "Destination time slot does not belong to Drops of Hope 2027."
            );
        }
        if (!lockedDest.isActive()) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "DESTINATION_SLOT_INACTIVE",
                "Cannot assign donor to an inactive time slot."
            );
        }
        if (lockedDest.getAllocatedCount() >= lockedDest.getMaxCapacity()) {
            throw new SlotOperationException(
                HttpStatus.CONFLICT,
                "DESTINATION_SLOT_FULL",
                "Destination time slot is already at full capacity ("
                    + lockedDest.getAllocatedCount()
                    + "/"
                    + lockedDest.getMaxCapacity()
                    + ")."
            );
        }
        if (lockedSource.getAllocatedCount() <= 0) {
            throw new SlotOperationException(
                HttpStatus.CONFLICT,
                "SOURCE_SLOT_EMPTY",
                "Source time slot seat count integrity check failed."
            );
        }

        // 4. Update source (-1) and destination (+1) occupancy atomically inside locked tx
        lockedSource.setAllocatedCount(lockedSource.getAllocatedCount() - 1);
        lockedDest.setAllocatedCount(lockedDest.getAllocatedCount() + 1);
        timeSlotRepository.saveAndFlush(lockedSource);
        timeSlotRepository.saveAndFlush(lockedDest);

        // 5. Update donor assignment & increment appointment version
        int nextVersion =
            (donor.getAppointmentVersion() == null || donor.getAppointmentVersion() < 1
                ? 1
                : donor.getAppointmentVersion())
                + 1;
        donor.setTimeSlot(lockedDest);
        donor.setStatus(RegistrationStatus.CONFIRMED);
        donor.setAppointmentVersion(nextVersion);
        donorRegistrationRepository.saveAndFlush(donor);

        // 6. Cancel any unsent queued/pending notifications containing the old appointment slot
        Instant now = Instant.now();
        String normalizedReason = trimToNull(request.reason());
        notificationJobRepository.cancelPendingJobsForDonor(
            donor.getId(),
            SUPERSEDED_JOB_TYPES,
            "Superseded by manual slot reassignment to " + lockedDest.getSlotLabel(),
            now
        );

        boolean previouslyNotified =
            notificationJobRepository.countSentNotificationsForDonor(
                event.getId(),
                donor.getId(),
                APPOINTMENT_NOTIFICATION_TYPES
            ) > 0;

        // 7. Record immutable audit entry
        AdminUser adminUser = resolveCurrentAdminUser();
        String regRef = AdminDonorViewMapper.toRegistrationReference(donor.getId());

        DonorSlotReassignmentAudit audit = new DonorSlotReassignmentAudit();
        audit.setEvent(event);
        audit.setDonorRegistration(donor);
        audit.setRegistrationReference(regRef);
        audit.setPreviousSlotId(lockedSource.getId());
        audit.setPreviousSlotLabel(lockedSource.getSlotLabel());
        audit.setNewSlotId(lockedDest.getId());
        audit.setNewSlotLabel(lockedDest.getSlotLabel());
        audit.setAdminUserId(adminUser == null ? null : adminUser.getId());
        audit.setAdminEmail(
            adminUser != null ? adminUser.getEmail() : resolveCurrentPrincipalName()
        );
        audit.setReason(normalizedReason);
        audit.setAppointmentVersion(nextVersion);
        DonorSlotReassignmentAudit savedAudit = auditRepository.saveAndFlush(audit);

        return new ReassignDonorSlotResponse(
            donor.getId(),
            regRef,
            donor.getFullName(),
            event.getEventDate(),
            lockedSource.getId(),
            lockedSource.getSlotLabel(),
            lockedDest.getId(),
            lockedDest.getSlotLabel(),
            lockedDest.getStartTime(),
            lockedDest.getEndTime(),
            nextVersion,
            previouslyNotified,
            normalizedReason,
            savedAudit.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<SlotAuditEntry> getAuditHistoryForDonor(UUID registrationId) {
        EventConfig event = requireActiveEvent();
        DonorRegistration reg = donorRegistrationRepository
            .findById(registrationId)
            .filter(found -> found.getEvent().getId().equals(event.getId()) && !found.isDeleted())
            .orElseThrow(
                () ->
                    new DonorNotFoundException(
                        "Donor registration was not found for this campaign."
                    )
            );
        return auditRepository
            .findByDonorRegistrationIdOrderByCreatedAtDesc(reg.getId())
            .stream()
            .map(a ->
                new SlotAuditEntry(
                    a.getId(),
                    a.getPreviousSlotId(),
                    a.getPreviousSlotLabel(),
                    a.getNewSlotId(),
                    a.getNewSlotLabel(),
                    a.getAdminEmail(),
                    a.getReason(),
                    a.getAppointmentVersion(),
                    a.getCreatedAt()
                )
            )
            .toList();
    }

    private TimeSlot lockSlot(UUID slotId) {
        return timeSlotRepository
            .findByIdForUpdate(slotId)
            .orElseThrow(
                () ->
                    new SlotOperationException(
                        HttpStatus.NOT_FOUND,
                        "SLOT_NOT_FOUND",
                        "Requested time slot does not exist."
                    )
            );
    }

    private AdminUser resolveCurrentAdminUser() {
        String email = resolveCurrentPrincipalName();
        if (email == null) {
            return null;
        }
        return adminUserRepository.findByEmailIgnoreCase(email).orElse(null);
    }

    private String resolveCurrentPrincipalName() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        return auth.getName();
    }

    private EventConfig requireActiveEvent() {
        int editionYear = registrationProperties.getEditionYear();
        return eventConfigRepository
            .findByEditionYear(editionYear)
            .orElseThrow(
                () ->
                    new EventNotConfiguredException(
                        "Campaign edition " + editionYear + " is not configured."
                    )
            );
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
