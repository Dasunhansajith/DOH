package lk.doh.notification;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import lk.doh.config.NotificationProperties;
import lk.doh.config.RegistrationProperties;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.exception.EventNotConfiguredException;
import lk.doh.exception.NoAvailableSlotsException;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.TimeSlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Domain lifecycle operations that assign/change donor time slots, update official event details,
 * and enqueue corresponding idempotent email notifications atomically.
 */
@Service
public class CampaignNotificationLifecycleService {

    private static final ZoneId COLOMBO_ZONE = ZoneId.of("Asia/Colombo");

    private final EventConfigRepository eventConfigRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final DonorRegistrationRepository donorRegistrationRepository;
    private final NotificationQueueService notificationQueueService;
    private final RegistrationProperties registrationProperties;
    private final NotificationProperties notificationProperties;

    public CampaignNotificationLifecycleService(
        EventConfigRepository eventConfigRepository,
        TimeSlotRepository timeSlotRepository,
        DonorRegistrationRepository donorRegistrationRepository,
        NotificationQueueService notificationQueueService,
        RegistrationProperties registrationProperties,
        NotificationProperties notificationProperties
    ) {
        this.eventConfigRepository = eventConfigRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.donorRegistrationRepository = donorRegistrationRepository;
        this.notificationQueueService = notificationQueueService;
        this.registrationProperties = registrationProperties;
        this.notificationProperties = notificationProperties;
    }

    /**
     * Assigns or changes a donor's appointment time slot atomically and enqueues either
     * {@code TIME_SLOT_ASSIGNED} or {@code TIME_SLOT_CHANGED}.
     */
    @Transactional
    public DonorRegistration assignOrChangeDonorTimeSlot(
        UUID registrationId,
        UUID targetSlotId,
        String changeReference
    ) {
        DonorRegistration registration = donorRegistrationRepository
            .findById(registrationId)
            .orElseThrow(
                () ->
                    new IllegalArgumentException(
                        "Donor registration not found for slot assignment."
                    )
            );
        if (
            registration.isDeleted()
                || registration.getStatus() == RegistrationStatus.CANCELLED
        ) {
            throw new IllegalStateException(
                "Cannot assign a time slot to a cancelled or deleted donor."
            );
        }

        TimeSlot previousSlot = registration.getTimeSlot();
        UUID previousSlotId = previousSlot == null ? null : previousSlot.getId();
        if (previousSlotId != null && previousSlotId.equals(targetSlotId)) {
            return registration;
        }

        Instant now = Instant.now();
        int incremented = timeSlotRepository.incrementAllocatedCountIfAvailable(targetSlotId, now);
        if (incremented != 1) {
            throw new NoAvailableSlotsException(
                "Target donation time slot is inactive or already at capacity."
            );
        }

        if (previousSlotId != null) {
            timeSlotRepository.decrementAllocatedCountIfAllocated(previousSlotId, now);
        }

        // Reload managed entities after clearAutomatically=true bulk @Modifying updates.
        DonorRegistration reloadedRegistration = donorRegistrationRepository
            .findById(registrationId)
            .orElseThrow();
        TimeSlot assignedSlot = timeSlotRepository
            .findById(targetSlotId)
            .orElseThrow(() -> new IllegalArgumentException("Target time slot not found."));
        TimeSlot reloadedPreviousSlot =
            previousSlotId == null
                ? null
                : timeSlotRepository.findById(previousSlotId).orElse(null);

        reloadedRegistration.setTimeSlot(assignedSlot);
        reloadedRegistration.setAppointmentVersion(reloadedRegistration.getAppointmentVersion() + 1);
        if (
            reloadedRegistration.getStatus() == RegistrationStatus.PENDING_SLOT
                || reloadedRegistration.getStatus() == RegistrationStatus.WAITLISTED
        ) {
            reloadedRegistration.setStatus(RegistrationStatus.CONFIRMED);
        }
        DonorRegistration saved = donorRegistrationRepository.saveAndFlush(reloadedRegistration);

        if (reloadedPreviousSlot == null) {
            notificationQueueService.queueTimeSlotAssigned(saved, assignedSlot, changeReference);
            notificationQueueService.queueAppointmentSmsIfEligible(saved);
        } else {
            notificationQueueService.queueTimeSlotChanged(
                saved,
                reloadedPreviousSlot,
                assignedSlot,
                changeReference
            );
        }

        return saved;
    }

    /**
     * Updates event schedule/venue details without inventing missing values and queues
     * {@code EVENT_DETAILS_UPDATED} emails for all non-cancelled registered donors.
     */
    @Transactional
    public int updateEventDetailsAndNotifyDonors(
        Integer editionYear,
        LocalDate eventDate,
        LocalTime startTime,
        LocalTime endTime,
        String venue,
        String notes
    ) {
        int resolvedEdition =
            editionYear == null ? registrationProperties.getEditionYear() : editionYear;
        EventConfig event = eventConfigRepository
            .findByEditionYear(resolvedEdition)
            .orElseThrow(
                () ->
                    new EventNotConfiguredException(
                        "Campaign edition " + resolvedEdition + " is not configured."
                    )
            );

        event.setEventDate(eventDate);
        event.setStartTime(startTime);
        event.setEndTime(endTime);
        event.setVenue(venue == null || venue.isBlank() ? null : venue.trim());
        if (notes != null) {
            event.setNotes(notes.trim());
        }
        EventConfig savedEvent = eventConfigRepository.saveAndFlush(event);

        String fingerprint = computeEventFingerprint(savedEvent);
        List<DonorRegistration> donors =
            donorRegistrationRepository.findByEventIdOrderByCreatedAtDesc(savedEvent.getId());
        int queuedCount = 0;
        for (DonorRegistration donor : donors) {
            if (
                donor.isDeleted()
                    || donor.getStatus() == RegistrationStatus.CANCELLED
            ) {
                continue;
            }
            NotificationJob queued =
                notificationQueueService.queueEventDetailsUpdated(donor, fingerprint);
            if (queued != null) {
                queuedCount++;
            }
        }
        return queuedCount;
    }

    /**
     * Enqueues idempotent {@code DONATION_REMINDER} notifications strictly when an official
     * {@code eventDate} is configured and today falls inside the reminder lead window.
     */
    @Transactional
    public int scheduleDueDonationReminders(LocalDate referenceDate) {
        int editionYear = registrationProperties.getEditionYear();
        EventConfig event = eventConfigRepository.findByEditionYear(editionYear).orElse(null);
        if (event == null || event.getEventDate() == null) {
            return 0;
        }

        LocalDate today = referenceDate != null ? referenceDate : LocalDate.now(COLOMBO_ZONE);
        LocalDate eventDate = event.getEventDate();
        LocalDate reminderWindowStart = eventDate.minusDays(
            Math.max(0, notificationProperties.getReminderDaysBeforeEvent())
        );

        if (today.isBefore(reminderWindowStart) || !today.isBefore(eventDate)) {
            return 0;
        }

        List<DonorRegistration> donors =
            donorRegistrationRepository.findByEventIdOrderByCreatedAtDesc(event.getId());
        int queued = 0;
        for (DonorRegistration donor : donors) {
            if (
                donor.isDeleted()
                    || donor.getStatus() == RegistrationStatus.CANCELLED
                    || donor.getStatus() == RegistrationStatus.CHECKED_IN
            ) {
                continue;
            }
            if (notificationQueueService.queueDonationReminder(donor, eventDate) != null) {
                queued++;
            }
        }
        return queued;
    }

    private String computeEventFingerprint(EventConfig event) {
        String raw =
            String.valueOf(event.getEventDate())
                + "|"
                + String.valueOf(event.getStartTime())
                + "|"
                + String.valueOf(event.getEndTime())
                + "|"
                + String.valueOf(event.getVenue());
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash).substring(0, 24);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable.", ex);
        }
    }
}
