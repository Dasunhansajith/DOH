package lk.doh.admin;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lk.doh.admin.AdminDonorDetailResponse.SlotAuditEntry;
import lk.doh.admin.AdminDonorListResponse.DonorListItem;
import lk.doh.config.RegistrationProperties;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.NotificationStatus;
import lk.doh.entity.NotificationType;
import lk.doh.entity.QrTicket;
import lk.doh.entity.TimeSlot;
import lk.doh.exception.EventNotConfiguredException;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.DonorSlotReassignmentAuditRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates Donor Management searches, secure single-donor detail lookups, and full export queries.
 */
@Service
public class AdminDonorManagementService {

    private static final Set<NotificationType> APPOINTMENT_NOTIFICATION_TYPES = EnumSet.of(
        NotificationType.REGISTRATION_CONFIRMATION,
        NotificationType.TIME_SLOT_ASSIGNED,
        NotificationType.TIME_SLOT_CHANGED,
        NotificationType.EVENT_DETAILS_UPDATED,
        NotificationType.APPOINTMENT_CONFIRMED
    );

    private static final List<NotificationStatus> CURRENT_VERSION_ACTIVE_STATUSES = List.of(
        NotificationStatus.QUEUED,
        NotificationStatus.PENDING,
        NotificationStatus.PROCESSING,
        NotificationStatus.SENT,
        NotificationStatus.DELIVERED
    );

    private final EventConfigRepository eventConfigRepository;
    private final DonorRegistrationRepository donorRegistrationRepository;
    private final QrTicketRepository qrTicketRepository;
    private final AdminDonorQueryRepository adminDonorQueryRepository;
    private final DonorSlotReassignmentAuditRepository auditRepository;
    private final NotificationJobRepository notificationJobRepository;
    private final RegistrationProperties registrationProperties;

    public AdminDonorManagementService(
        EventConfigRepository eventConfigRepository,
        DonorRegistrationRepository donorRegistrationRepository,
        QrTicketRepository qrTicketRepository,
        AdminDonorQueryRepository adminDonorQueryRepository,
        DonorSlotReassignmentAuditRepository auditRepository,
        NotificationJobRepository notificationJobRepository,
        RegistrationProperties registrationProperties
    ) {
        this.eventConfigRepository = eventConfigRepository;
        this.donorRegistrationRepository = donorRegistrationRepository;
        this.qrTicketRepository = qrTicketRepository;
        this.adminDonorQueryRepository = adminDonorQueryRepository;
        this.auditRepository = auditRepository;
        this.notificationJobRepository = notificationJobRepository;
        this.registrationProperties = registrationProperties;
    }

    @Transactional(readOnly = true)
    public AdminDonorListResponse listDonors(AdminDonorFilter filter, int page, int size) {
        EventConfig event = requireActiveEvent();
        int safePage = Math.max(0, page);
        int safeSize = Math.min(50, Math.max(1, size));

        Page<AdminDonorRowResult> resultPage = adminDonorQueryRepository.findFilteredPage(
            event.getId(),
            filter,
            PageRequest.of(safePage, safeSize)
        );

        List<DonorListItem> items = resultPage
            .getContent()
            .stream()
            .map(this::toListItem)
            .toList();

        return new AdminDonorListResponse(
            items,
            resultPage.getNumber(),
            resultPage.getSize(),
            resultPage.getTotalElements(),
            resultPage.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public List<AdminDonorRowResult> findAllMatchingForExport(AdminDonorFilter filter) {
        EventConfig event = requireActiveEvent();
        return adminDonorQueryRepository.findAllFiltered(event.getId(), filter);
    }

    @Transactional(readOnly = true)
    public AdminDonorDetailResponse getDonorDetails(UUID registrationId) {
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

        QrTicket ticket = qrTicketRepository.findByDonorRegistrationId(reg.getId()).orElse(null);
        TimeSlot slot = reg.getTimeSlot();
        int apptVersion =
            reg.getAppointmentVersion() == null ? 0 : Math.max(0, reg.getAppointmentVersion());
        boolean previouslyNotified =
            notificationJobRepository.countSentNotificationsForDonor(
                event.getId(),
                reg.getId(),
                APPOINTMENT_NOTIFICATION_TYPES
            ) > 0;
        boolean currentVersionNotified =
            apptVersion > 0
                && notificationJobRepository
                    .existsByDonorRegistrationIdAndChannelAndNotificationTypeAndAppointmentVersionAndStatusIn(
                        reg.getId(),
                        lk.doh.entity.NotificationChannel.EMAIL,
                        NotificationType.APPOINTMENT_CONFIRMED,
                        apptVersion,
                        CURRENT_VERSION_ACTIVE_STATUSES
                    );
        boolean pendingUpdatedNotification =
            previouslyNotified && slot != null && apptVersion > 1 && !currentVersionNotified;

        List<SlotAuditEntry> auditEntries = auditRepository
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

        return new AdminDonorDetailResponse(
            reg.getId(),
            AdminDonorViewMapper.toRegistrationReference(reg.getId()),
            reg.getFullName(),
            reg.getEmail(),
            reg.getPhone(),
            reg.getDateOfBirth(),
            reg.getBloodGroup(),
            reg.isSliitStudent(),
            reg.getItNumber(),
            reg.getFaculty(),
            reg.getAcademicYear(),
            reg.getSemester(),
            reg.getStatus(),
            AdminDonorViewMapper.resolveSlotAssignmentStatus(reg),
            slot == null ? null : slot.getId(),
            slot == null ? null : slot.getSlotLabel(),
            slot == null ? null : slot.getStartTime(),
            slot == null ? null : slot.getEndTime(),
            event.getEventDate(),
            event.getVenue(),
            apptVersion,
            previouslyNotified,
            pendingUpdatedNotification,
            ticket == null ? null : AdminDonorViewMapper.toTicketReference(ticket.getId()),
            ticket == null ? null : ticket.getStatus(),
            ticket == null ? null : ticket.getIssuedAt(),
            AdminDonorViewMapper.resolveCheckInStatus(reg, ticket),
            ticket == null ? null : ticket.getCheckedInAt(),
            reg.getCreatedAt(),
            auditEntries
        );
    }

    private DonorListItem toListItem(AdminDonorRowResult row) {
        DonorRegistration reg = row.registration();
        QrTicket ticket = row.ticket();
        TimeSlot slot = reg.getTimeSlot();

        return new DonorListItem(
            reg.getId(),
            AdminDonorViewMapper.toRegistrationReference(reg.getId()),
            reg.getFullName(),
            reg.getItNumber(),
            reg.getCreatedAt(),
            reg.getStatus(),
            AdminDonorViewMapper.resolveSlotAssignmentStatus(reg),
            slot == null ? null : slot.getSlotLabel(),
            slot == null ? null : slot.getStartTime(),
            slot == null ? null : slot.getEndTime(),
            ticket == null ? null : AdminDonorViewMapper.toTicketReference(ticket.getId()),
            ticket == null ? null : ticket.getStatus(),
            AdminDonorViewMapper.resolveCheckInStatus(reg, ticket),
            ticket == null ? null : ticket.getCheckedInAt()
        );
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
}
