package lk.doh.service;

import java.time.Instant;
import java.util.List;
import lk.doh.config.RegistrationProperties;
import lk.doh.dto.AssignedTimeSlotSummary;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.dto.DonorRegistrationResponse;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.exception.DuplicateRegistrationException;
import lk.doh.exception.EligibilityPolicyException;
import lk.doh.exception.EventNotConfiguredException;
import lk.doh.exception.NoAvailableSlotsException;
import lk.doh.exception.RegistrationClosedException;
import lk.doh.notification.NotificationQueueService;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.service.DonorRegistrationValidator.NormalizedDonorInput;
import lk.doh.ticket.IssuedQrTicket;
import lk.doh.ticket.QrTicketIssuanceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Atomic donor registration and backend-controlled earliest-slot allocation service.
 */
@Service
public class RegistrationService {

    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);
    private static final int MAX_SLOT_ALLOCATION_RETRIES = 3;

    private final EventConfigRepository eventConfigRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final DonorRegistrationRepository donorRegistrationRepository;
    private final RegistrationProperties registrationProperties;
    private final QrTicketIssuanceService qrTicketIssuanceService;
    private final NotificationQueueService notificationQueueService;

    public RegistrationService(
        EventConfigRepository eventConfigRepository,
        TimeSlotRepository timeSlotRepository,
        DonorRegistrationRepository donorRegistrationRepository,
        RegistrationProperties registrationProperties,
        QrTicketIssuanceService qrTicketIssuanceService,
        NotificationQueueService notificationQueueService
    ) {
        this.eventConfigRepository = eventConfigRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.donorRegistrationRepository = donorRegistrationRepository;
        this.registrationProperties = registrationProperties;
        this.qrTicketIssuanceService = qrTicketIssuanceService;
        this.notificationQueueService = notificationQueueService;
    }

    @Transactional
    public DonorRegistrationResponse registerDonor(DonorRegistrationRequest request) {
        NormalizedDonorInput normalized = DonorRegistrationValidator.validateAndNormalize(request);

        Integer editionYear = registrationProperties.getEditionYear();
        EventConfig event = eventConfigRepository
            .findByEditionYear(editionYear)
            .orElseThrow(
                () ->
                    new EventNotConfiguredException(
                        "Campaign registration is not configured for edition " + editionYear + "."
                    )
            );

        if (!event.isRegistrationOpen()) {
            throw new RegistrationClosedException(
                "Donor registration is currently closed for this campaign."
            );
        }
        if (
            event.getRegistrationDeadline() != null
                && !Instant.now().isBefore(event.getRegistrationDeadline())
        ) {
            throw new RegistrationClosedException(
                "The donor registration deadline has passed and submissions are currently closed."
            );
        }

        Integer minimumAgeYears = registrationProperties.getMinimumAgeYears();
        if (minimumAgeYears != null) {
            int donorAge = DonorRegistrationValidator.calculateAgeYears(
                normalized.dateOfBirth(),
                event.getEventDate()
            );
            if (donorAge < minimumAgeYears) {
                throw new EligibilityPolicyException(
                    "Donor does not meet the configured minimum age requirement of "
                        + minimumAgeYears
                        + " years."
                );
            }
        }

        if (donorRegistrationRepository.existsByEventIdAndEmailIgnoreCase(
            event.getId(),
            normalized.email()
        )) {
            throw new DuplicateRegistrationException(
                "A registration with this email address already exists for this campaign."
            );
        }

        TimeSlot allocatedSlot = null;
        RegistrationStatus targetStatus = RegistrationStatus.CONFIRMED;
        int appointmentVersion = 0;

        if (event.getScheduleStatus() != EventScheduleStatus.CONFIRMED) {
            targetStatus = RegistrationStatus.PENDING_SLOT;
        } else if (event.isAutoSlotAllocationEnabled()) {
            long activeSlotCount = timeSlotRepository.countByEventIdAndActiveTrue(event.getId());
            if (activeSlotCount == 0) {
                targetStatus = RegistrationStatus.PENDING_SLOT;
            } else {
                allocatedSlot = tryAllocateEarliestAvailableSlot(event.getId());
                if (allocatedSlot == null) {
                    if (registrationProperties.isAllowWaitlistWhenFull()) {
                        targetStatus = RegistrationStatus.WAITLISTED;
                    } else {
                        throw new NoAvailableSlotsException(
                            "All donation time slots are currently full. Please check back later."
                        );
                    }
                } else {
                    appointmentVersion = 1;
                }
            }
        }

        DonorRegistration registration = new DonorRegistration();
        registration.setEvent(eventConfigRepository.getReferenceById(event.getId()));
        if (allocatedSlot != null) {
            registration.setTimeSlot(timeSlotRepository.getReferenceById(allocatedSlot.getId()));
        }
        registration.setFullName(normalized.fullName());
        registration.setEmail(normalized.email());
        registration.setPhone(normalized.phone());
        registration.setDateOfBirth(normalized.dateOfBirth());
        registration.setBloodGroup(request.bloodGroup());
        registration.setSliitStudent(Boolean.TRUE.equals(request.isSliitStudent()));
        registration.setItNumber(normalized.itNumber());
        registration.setFaculty(request.faculty());
        registration.setAcademicYear(request.academicYear());
        registration.setSemester(request.semester());
        registration.setConsentAccepted(true);
        registration.setNotificationConsent(true);
        registration.setAppointmentVersion(appointmentVersion);
        registration.setStatus(targetStatus);

        DonorRegistration saved;
        try {
            saved = donorRegistrationRepository.saveAndFlush(registration);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateRegistrationException(
                "A registration with this email address already exists for this campaign."
            );
        }

        log.info(
            "Processed donor registration id={} edition={} status={} slotAssigned={}",
            saved.getId(),
            editionYear,
            saved.getStatus(),
            allocatedSlot != null
        );

        IssuedQrTicket issuedTicket = qrTicketIssuanceService.issueTicketForRegistration(saved);
        notificationQueueService.queueRegistrationConfirmation(saved);
        notificationQueueService.queueAppointmentSmsIfEligible(saved);

        AssignedTimeSlotSummary slotSummary =
            allocatedSlot == null
                ? null
                : new AssignedTimeSlotSummary(
                    allocatedSlot.getId(),
                    allocatedSlot.getSlotLabel(),
                    allocatedSlot.getStartTime(),
                    allocatedSlot.getEndTime()
                );

        String message;
        if (targetStatus == RegistrationStatus.PENDING_SLOT) {
            message =
                "Registration successful! Your donation time slot will be assigned and shared with you later.";
        } else if (targetStatus == RegistrationStatus.WAITLISTED) {
            message =
                "Your registration has been recorded on the waitlist. You will be notified if a slot opens.";
        } else {
            message =
                "Your registration is confirmed and the earliest available donation slot has been assigned.";
        }

        boolean confirmedAppointment =
            saved.getStatus() == RegistrationStatus.CONFIRMED && allocatedSlot != null;

        return new DonorRegistrationResponse(
            saved.getId(),
            saved.getStatus(),
            slotSummary,
            message,
            issuedTicket.ticketId(),
            issuedTicket.ticketStatus(),
            issuedTicket.qrCodeDataUrl(),
            confirmedAppointment ? event.getEventDate() : null,
            confirmedAppointment ? event.getVenue() : null,
            confirmedAppointment ? event.getVenueAddress() : null,
            confirmedAppointment ? event.getTimeZone() : null
        );
    }

    private TimeSlot tryAllocateEarliestAvailableSlot(java.util.UUID eventId) {
        for (int attempt = 0; attempt < MAX_SLOT_ALLOCATION_RETRIES; attempt++) {
            List<TimeSlot> candidates = timeSlotRepository.findAvailableSlotsForUpdate(
                eventId,
                PageRequest.of(0, 1)
            );
            if (candidates.isEmpty()) {
                return null;
            }

            TimeSlot candidate = candidates.get(0);
            int updated = timeSlotRepository.incrementAllocatedCountIfAvailable(
                candidate.getId(),
                Instant.now()
            );
            if (updated == 1) {
                return candidate;
            }
        }
        return null;
    }
}
