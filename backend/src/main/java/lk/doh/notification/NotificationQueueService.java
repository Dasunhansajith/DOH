package lk.doh.notification;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lk.doh.config.NotificationProperties;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationStatus;
import lk.doh.entity.NotificationType;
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

    private NotificationJob enqueueEmailJob(
        DonorRegistration registration,
        NotificationType type,
        String idempotencyKey,
        String payloadMetadata
    ) {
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

