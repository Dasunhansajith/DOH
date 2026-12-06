package lk.doh.notification;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lk.doh.config.NotificationProperties;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationStatus;
import lk.doh.entity.RegistrationStatus;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.ticket.QrTicketRedemptionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Isolated {@code REQUIRES_NEW} transaction boundary helper for claiming, rendering, and
 * recording delivery outcomes on {@link NotificationJob} without holding DB locks over SMTP/SMS I/O.
 */
@Service
public class NotificationJobTransactionHelper {

    public record PreparedEmailDispatch(
        UUID jobId,
        TransactionalEmailMessage message,
        boolean disabled
    ) {}

    public record PreparedSmsDispatch(
        UUID jobId,
        SmsMessage message,
        String providerName,
        boolean disabled
    ) {}

    private final NotificationJobRepository notificationJobRepository;
    private final QrTicketRedemptionTokenRepository redemptionTokenRepository;
    private final QrTicketRedemptionService redemptionService;
    private final NotificationTemplateService templateService;
    private final TransactionalEmailProvider emailProvider;
    private final TransactionalSmsProvider smsProvider;
    private final NotificationProperties notificationProperties;

    public NotificationJobTransactionHelper(
        NotificationJobRepository notificationJobRepository,
        QrTicketRedemptionTokenRepository redemptionTokenRepository,
        QrTicketRedemptionService redemptionService,
        NotificationTemplateService templateService,
        TransactionalEmailProvider emailProvider,
        TransactionalSmsProvider smsProvider,
        NotificationProperties notificationProperties
    ) {
        this.notificationJobRepository = notificationJobRepository;
        this.redemptionTokenRepository = redemptionTokenRepository;
        this.redemptionService = redemptionService;
        this.templateService = templateService;
        this.emailProvider = emailProvider;
        this.smsProvider = smsProvider;
        this.notificationProperties = notificationProperties;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public PreparedEmailDispatch claimAndPrepare(UUID jobId) {
        Instant now = Instant.now();
        int claimed = notificationJobRepository.claimPendingJob(jobId, now);
        if (claimed != 1) {
            return null;
        }

        NotificationJob job = notificationJobRepository.findDetailedById(jobId).orElse(null);
        if (job == null || job.getChannel() != NotificationChannel.EMAIL) {
            return null;
        }
        DonorRegistration donor = job.getDonorRegistration();
        if (donor.isDeleted()) {
            markDeletedCancelled(job);
            return null;
        }
        if (isObsoleteAppointmentVersion(job)) {
            markObsoleteCancelled(job);
            return null;
        }

        if (!emailProvider.isConfigured()) {
            NotificationStatus disabledStatus =
                notificationProperties.isKeepPendingWhenDisabled()
                    ? NotificationStatus.PENDING
                    : NotificationStatus.DELIVERY_DISABLED;
            job.setStatus(disabledStatus);
            job.setProviderName(emailProvider.getProviderName());
            job.setProviderStatus("UNCONFIGURED");
            job.setDeliveryAttemptStartedAt(null);
            job.setNextAttemptAt(null);
            job.setLastError(
                "Email delivery disabled: transactional email provider credentials are not configured."
            );
            notificationJobRepository.saveAndFlush(job);
            return new PreparedEmailDispatch(jobId, null, true);
        }

        String redemptionUrl = redemptionService.issueRedemptionLinkForEmail(job);
        NotificationTemplateContent content = templateService.render(
            job,
            redemptionUrl,
            job.getPayloadMetadata()
        );
        TransactionalEmailMessage message = new TransactionalEmailMessage(
            job.getRecipient(),
            content.subject(),
            content.htmlBody(),
            content.plainTextBody()
        );
        return new PreparedEmailDispatch(jobId, message, false);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public PreparedSmsDispatch claimAndPrepareSms(UUID jobId) {
        Instant now = Instant.now();
        int claimed = notificationJobRepository.claimPendingJob(jobId, now);
        if (claimed != 1) {
            return null;
        }

        NotificationJob job = notificationJobRepository.findDetailedById(jobId).orElse(null);
        if (job == null || job.getChannel() != NotificationChannel.SMS) {
            return null;
        }
        DonorRegistration donor = job.getDonorRegistration();
        if (donor.isDeleted()) {
            markDeletedCancelled(job);
            return null;
        }
        if (
            donor.getStatus() == RegistrationStatus.CANCELLED
                || !donor.isNotificationConsent()
                || donor.getTimeSlot() == null
        ) {
            markIneligibleSmsCancelled(job);
            return null;
        }
        if (isObsoleteAppointmentVersion(job)) {
            markObsoleteCancelled(job);
            return null;
        }

        if (!smsProvider.isConfigured()) {
            NotificationStatus disabledStatus =
                notificationProperties.isKeepPendingWhenDisabled()
                    ? NotificationStatus.QUEUED
                    : NotificationStatus.DELIVERY_DISABLED;
            job.setStatus(disabledStatus);
            job.setProviderName(smsProvider.providerName());
            job.setProviderStatus("UNCONFIGURED");
            job.setDeliveryAttemptStartedAt(null);
            job.setNextAttemptAt(null);
            job.setLastError(
                "SMS delivery disabled: SMS gateway credentials are not configured."
            );
            notificationJobRepository.saveAndFlush(job);
            return new PreparedSmsDispatch(jobId, null, smsProvider.providerName(), true);
        }

        DonorRegistration registration = job.getDonorRegistration();
        String smsBody = templateService.renderAppointmentSms(
            registration,
            job.getAppointmentVersion()
        );
        String ref =
            "REG-"
                + registration.getId().toString().replace("-", "").toUpperCase().substring(0, 8);
        SmsMessage smsMessage = new SmsMessage(job.getRecipient(), smsBody, ref);
        return new PreparedSmsDispatch(jobId, smsMessage, smsProvider.providerName(), false);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSent(UUID jobId, EmailSendResult result) {
        NotificationJob job = notificationJobRepository.findById(jobId).orElse(null);
        if (job == null) {
            return;
        }
        job.setStatus(NotificationStatus.SENT);
        job.setSentAt(Instant.now());
        job.setDeliveryAttemptStartedAt(null);
        job.setNextAttemptAt(null);
        job.setLastError(null);
        job.setProviderName(truncate(result.providerName(), 60));
        job.setProviderStatus("ACCEPTED");
        job.setProviderMessageId(truncate(result.providerMessageId(), 200));
        notificationJobRepository.saveAndFlush(job);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSmsSent(UUID jobId, SmsSendResult result) {
        NotificationJob job = notificationJobRepository.findById(jobId).orElse(null);
        if (job == null) {
            return;
        }
        job.setStatus(NotificationStatus.SENT);
        job.setSentAt(Instant.now());
        job.setDeliveryAttemptStartedAt(null);
        job.setNextAttemptAt(null);
        job.setLastError(null);
        job.setProviderName(truncate(result.providerName(), 60));
        job.setProviderStatus(truncate(result.providerStatus(), 60));
        job.setProviderMessageId(truncate(result.providerMessageId(), 200));
        notificationJobRepository.saveAndFlush(job);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean confirmDelivered(UUID jobId, String providerStatus) {
        NotificationJob job = notificationJobRepository.findById(jobId).orElse(null);
        if (job == null || job.getStatus() != NotificationStatus.SENT) {
            return false;
        }
        job.setStatus(NotificationStatus.DELIVERED);
        job.setDeliveredAt(Instant.now());
        if (providerStatus != null && !providerStatus.isBlank()) {
            job.setProviderStatus(truncate(providerStatus.trim(), 60));
        } else {
            job.setProviderStatus("DELIVERED");
        }
        notificationJobRepository.saveAndFlush(job);
        return true;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(UUID jobId, String safeErrorMessage, boolean retryable) {
        NotificationJob job = notificationJobRepository.findById(jobId).orElse(null);
        if (job == null) {
            return;
        }
        Instant now = Instant.now();
        int nextRetryCount = job.getRetryCount() + 1;
        job.setRetryCount(nextRetryCount);
        job.setDeliveryAttemptStartedAt(null);
        job.setProviderStatus("ERROR");
        job.setLastError(truncate(safeErrorMessage, 500));

        if (retryable && nextRetryCount < job.getMaxRetries()) {
            long exponent = Math.min(20L, Math.max(0L, nextRetryCount - 1L));
            long delaySeconds = Math.min(
                notificationProperties.getRetryMaxDelaySeconds(),
                notificationProperties.getRetryBaseDelaySeconds() * (1L << exponent)
            );
            job.setStatus(
                job.getChannel() == NotificationChannel.SMS
                    ? NotificationStatus.QUEUED
                    : NotificationStatus.PENDING
            );
            job.setNextAttemptAt(now.plusSeconds(delaySeconds));
        } else {
            job.setStatus(NotificationStatus.FAILED);
            job.setNextAttemptAt(null);
            if (job.getChannel() == NotificationChannel.EMAIL) {
                redemptionTokenRepository.revokeUnredeemedByNotificationJobId(jobId, now);
            }
        }
        notificationJobRepository.saveAndFlush(job);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recoverStaleProcessingJobs(Instant staleBefore) {
        return notificationJobRepository.recoverStaleProcessingJobs(staleBefore, Instant.now());
    }

    private boolean isObsoleteAppointmentVersion(NotificationJob job) {
        Integer jobVersion = job.getAppointmentVersion();
        Integer donorVersion = job.getDonorRegistration().getAppointmentVersion();
        return jobVersion != null && donorVersion != null && !Objects.equals(jobVersion, donorVersion);
    }

    private void markObsoleteCancelled(NotificationJob job) {
        Instant now = Instant.now();
        job.setStatus(NotificationStatus.CANCELLED);
        job.setDeliveryAttemptStartedAt(null);
        job.setNextAttemptAt(null);
        job.setProviderStatus("SUPERSEDED");
        job.setLastError(
            "Superseded by newer appointment update (current v"
                + job.getDonorRegistration().getAppointmentVersion()
                + ")."
        );
        if (job.getChannel() == NotificationChannel.EMAIL) {
            redemptionTokenRepository.revokeUnredeemedByNotificationJobId(job.getId(), now);
        }
        notificationJobRepository.saveAndFlush(job);
    }

    private void markIneligibleSmsCancelled(NotificationJob job) {
        job.setStatus(NotificationStatus.CANCELLED);
        job.setDeliveryAttemptStartedAt(null);
        job.setNextAttemptAt(null);
        job.setProviderStatus("INELIGIBLE");
        job.setLastError(
            "Cancelled because donor registration is cancelled, missing consent, or unassigned."
        );
        notificationJobRepository.saveAndFlush(job);
    }

    private void markDeletedCancelled(NotificationJob job) {
        Instant now = Instant.now();
        job.setStatus(NotificationStatus.CANCELLED);
        job.setDeliveryAttemptStartedAt(null);
        job.setNextAttemptAt(null);
        job.setProviderStatus("DONOR_DELETED");
        job.setLastError("Cancelled because donor registration was deleted.");
        if (job.getChannel() == NotificationChannel.EMAIL) {
            redemptionTokenRepository.revokeUnredeemedByNotificationJobId(job.getId(), now);
        }
        notificationJobRepository.saveAndFlush(job);
    }

    private void markIneligibleSmsCancelled(NotificationJob job) {
        job.setStatus(NotificationStatus.CANCELLED);
        job.setDeliveryAttemptStartedAt(null);
        job.setNextAttemptAt(null);
        job.setProviderStatus("INELIGIBLE");
        job.setLastError(
            "Cancelled because donor registration is cancelled, missing consent, or unassigned."
        );
        notificationJobRepository.saveAndFlush(job);
    }

    private String truncate(String value, int maxLen) {
        if (value == null) return null;
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
