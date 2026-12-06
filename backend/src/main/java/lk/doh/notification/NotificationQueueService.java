package lk.doh.notification;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lk.doh.config.NotificationProperties;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationStatus;
import lk.doh.entity.NotificationType;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.repository.NotificationJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Enqueues transaction-safe, idempotent outbound email notification jobs and emits
 * {@link NotificationQueuedEvent} for strictly post-commit async delivery.
 */
@Service
public class NotificationQueueService {

    private static final Logger log = LoggerFactory.getLogger(NotificationQueueService.class);

    private static final List<NotificationStatus> ACTIVE_OR_SENT_SMS_STATUSES = List.of(
        NotificationStatus.QUEUED,
        NotificationStatus.PENDING,
        NotificationStatus.PROCESSING,
        NotificationStatus.SENT,
        NotificationStatus.DELIVERED
    );

    private final NotificationJobRepository notificationJobRepository;
    private final NotificationProperties notificationProperties;
    private final ApplicationEventPublisher eventPublisher;

    public NotificationQueueService(
        NotificationJobRepository notificationJobRepository,
        NotificationProperties notificationProperties,
        ApplicationEventPublisher eventPublisher
    ) {
        this.notificationJobRepository = notificationJobRepository;
        this.notificationProperties = notificationProperties;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public NotificationJob queueRegistrationConfirmation(DonorRegistration registration) {
        String idempotencyKey = "REG_CONFIRM:" + registration.getId();
        return enqueueEmailJob(
            registration,
            NotificationType.REGISTRATION_CONFIRMATION,
            idempotencyKey,
            null
        );
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public NotificationJob queueTimeSlotAssigned(
        DonorRegistration registration,
        TimeSlot assignedSlot,
        String changeReference
    ) {
        String baseKey = "SLOT_ASSIGNED:" + registration.getId() + ":" + assignedSlot.getId();
        String idempotencyKey =
            changeReference != null && !changeReference.isBlank()
                ? baseKey + ":" + changeReference.trim()
                : baseKey;
        return enqueueEmailJob(
            registration,
            NotificationType.TIME_SLOT_ASSIGNED,
            idempotencyKey,
            null
        );
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public NotificationJob queueTimeSlotChanged(
        DonorRegistration registration,
        TimeSlot previousSlot,
        TimeSlot newSlot,
        String changeReference
    ) {
        String prevId = previousSlot == null ? "NONE" : previousSlot.getId().toString();
        String baseKey =
            "SLOT_CHANGED:" + registration.getId() + ":" + prevId + ":" + newSlot.getId();
        String idempotencyKey =
            changeReference != null && !changeReference.isBlank()
                ? baseKey + ":" + changeReference.trim()
                : baseKey;

        String previousSlotSummary =
            previousSlot == null
                ? null
                : NotificationTemplateService.formatTimeSlot(
                    previousSlot,
                    registration.getStatus()
                );

        return enqueueEmailJob(
            registration,
            NotificationType.TIME_SLOT_CHANGED,
            idempotencyKey,
            previousSlotSummary
        );
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public NotificationJob queueEventDetailsUpdated(
        DonorRegistration registration,
        String eventFingerprint
    ) {
        String idempotencyKey = "EVENT_UPDATED:" + registration.getId() + ":" + eventFingerprint;
        return enqueueEmailJob(
            registration,
            NotificationType.EVENT_DETAILS_UPDATED,
            idempotencyKey,
            null
        );
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public NotificationJob queueDonationReminder(
        DonorRegistration registration,
        LocalDate eventDate
    ) {
        if (eventDate == null) {
            throw new IllegalStateException(
                "Cannot queue donation reminder notification before eventDate is configured."
            );
        }
        String idempotencyKey = "DONATION_REMINDER:" + registration.getId() + ":" + eventDate;
        return enqueueEmailJob(
            registration,
            NotificationType.DONATION_REMINDER,
            idempotencyKey,
            null
        );
    }

    /**
     * Enqueues at most one automatic appointment confirmation SMS when the donor registration,
     * assigned time slot, campaign schedule, notification consent, and Sri Lankan mobile number
     * are all valid and confirmed.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public NotificationJob queueAppointmentSmsIfEligible(DonorRegistration registration) {
        if (
            registration == null
                || registration.isDeleted()
                || registration.getStatus() != RegistrationStatus.CONFIRMED
                || !registration.isNotificationConsent()
        ) {
            return null;
        }

        EventConfig event = registration.getEvent();
        if (event == null || event.getScheduleStatus() != EventScheduleStatus.CONFIRMED) {
            return null;
        }

        TimeSlot slot = registration.getTimeSlot();
        if (slot == null || !slot.isActive()) {
            return null;
        }

        String canonicalPhone = ConfigurableHttpSmsProvider.normalizeSriLankanE164(
            registration.getPhone()
        );
        if (canonicalPhone == null) {
            return null;
        }

        String idempotencyKey = "AUTO_SMS_CONFIRM:" + registration.getId();
        if (notificationJobRepository.existsByIdempotencyKey(idempotencyKey)) {
            log.debug(
                "Skipping duplicate automatic SMS job registrationId={}",
                registration.getId()
            );
            return null;
        }

        if (
            notificationJobRepository
                .existsByDonorRegistrationIdAndChannelAndNotificationTypeAndStatusIn(
                    registration.getId(),
                    NotificationChannel.SMS,
                    NotificationType.APPOINTMENT_CONFIRMED,
                    ACTIVE_OR_SENT_SMS_STATUSES
                )
        ) {
            log.debug(
                "Skipping automatic SMS job because appointment SMS already active/sent registrationId={}",
                registration.getId()
            );
            return null;
        }

        int apptVersion =
            registration.getAppointmentVersion() == null || registration.getAppointmentVersion() < 1
                ? 1
                : registration.getAppointmentVersion();

        NotificationJob job = new NotificationJob();
        job.setDonorRegistration(registration);
        job.setChannel(NotificationChannel.SMS);
        job.setNotificationType(NotificationType.APPOINTMENT_CONFIRMED);
        job.setIdempotencyKey(idempotencyKey);
        job.setRecipient(canonicalPhone);
        job.setAppointmentVersion(apptVersion);
        job.setStatus(NotificationStatus.QUEUED);
        job.setProviderStatus("QUEUED");
        job.setRetryCount(0);
        job.setMaxRetries(Math.max(1, notificationProperties.getMaxRetries()));
        job.setNextAttemptAt(Instant.now());

        NotificationJob saved;
        try {
            saved = notificationJobRepository.saveAndFlush(job);
        } catch (DataIntegrityViolationException ex) {
            log.debug(
                "Duplicate automatic SMS idempotency constraint skipped registrationId={}",
                registration.getId()
            );
            return null;
        }

        UUID jobId = saved.getId();
        eventPublisher.publishEvent(new NotificationQueuedEvent(jobId, NotificationChannel.SMS));
        log.info(
            "Queued automatic SMS notification jobId={} registrationId={} type={}",
            jobId,
            registration.getId(),
            NotificationType.APPOINTMENT_CONFIRMED
        );
        return saved;
    }

    private NotificationJob enqueueEmailJob(
        DonorRegistration registration,
        NotificationType type,
        String idempotencyKey,
        String payloadMetadata
    ) {
        if (registration == null || registration.isDeleted()) {
            log.debug("Skipping notification job enqueue because donor registration is deleted");
            return null;
        }
        if (notificationJobRepository.existsByIdempotencyKey(idempotencyKey)) {
            log.debug(
                "Skipping duplicate notification job registrationId={} type={}",
                registration.getId(),
                type
            );
            return null;
        }

        NotificationJob job = new NotificationJob();
        job.setDonorRegistration(registration);
        job.setChannel(NotificationChannel.EMAIL);
        job.setNotificationType(type);
        job.setIdempotencyKey(idempotencyKey);
        job.setRecipient(registration.getEmail());
        job.setPayloadMetadata(truncate(payloadMetadata, 1000));
        job.setStatus(NotificationStatus.PENDING);
        job.setRetryCount(0);
        job.setMaxRetries(Math.max(1, notificationProperties.getMaxRetries()));
        job.setNextAttemptAt(Instant.now());

        NotificationJob saved;
        try {
            saved = notificationJobRepository.saveAndFlush(job);
        } catch (DataIntegrityViolationException ex) {
            log.debug(
                "Duplicate notification idempotency constraint skipped registrationId={} type={}",
                registration.getId(),
                type
            );
            return null;
        }

        UUID jobId = saved.getId();
        eventPublisher.publishEvent(new NotificationQueuedEvent(jobId));
        log.info(
            "Queued email notification jobId={} registrationId={} type={}",
            jobId,
            registration.getId(),
            type
        );
        return saved;
    }

    private String truncate(String value, int maxLen) {
        if (value == null) return null;
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
