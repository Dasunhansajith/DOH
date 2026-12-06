package lk.doh.admin;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lk.doh.admin.AdminNotificationHistoryResponse.NotificationHistoryItem;
import lk.doh.admin.AdminNotificationPreviewResponse.EligibleRecipientPreview;
import lk.doh.admin.AdminNotificationPreviewResponse.ExcludedRecipientPreview;
import lk.doh.config.NotificationProperties;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationStatus;
import lk.doh.entity.NotificationType;
import lk.doh.entity.RegistrationStatus;
import lk.doh.exception.EventNotConfiguredException;
import lk.doh.notification.ConfigurableHttpSmsProvider;
import lk.doh.notification.NotificationJobTransactionHelper;
import lk.doh.notification.NotificationQueuedEvent;
import lk.doh.notification.NotificationTemplateContent;
import lk.doh.notification.NotificationTemplateService;
import lk.doh.notification.TransactionalEmailProvider;
import lk.doh.notification.TransactionalSmsProvider;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates explicit admin-triggered Email and SMS appointment notifications, including
 * pre-send recipient evaluation, consent & duplicate guards, sample previews, and masked history.
 */
@Service
public class AdminNotificationService {

    private static final int EVENT_EDITION_YEAR = 2027;
    private static final int MAX_PREVIEW_ITEMS = 50;
    private static final int MAX_HISTORY_ITEMS = 100;
    private static final List<NotificationStatus> ACTIVE_OR_COMPLETED_STATUSES = List.of(
        NotificationStatus.QUEUED,
        NotificationStatus.PENDING,
        NotificationStatus.PROCESSING,
        NotificationStatus.SENT,
        NotificationStatus.DELIVERED
    );

    private final EventConfigRepository eventConfigRepository;
    private final DonorRegistrationRepository donorRegistrationRepository;
    private final NotificationJobRepository notificationJobRepository;
    private final NotificationProperties notificationProperties;
    private final TransactionalEmailProvider emailProvider;
    private final TransactionalSmsProvider smsProvider;
    private final NotificationTemplateService templateService;
    private final NotificationJobTransactionHelper txHelper;
    private final ApplicationEventPublisher eventPublisher;

    public AdminNotificationService(
        EventConfigRepository eventConfigRepository,
        DonorRegistrationRepository donorRegistrationRepository,
        NotificationJobRepository notificationJobRepository,
        NotificationProperties notificationProperties,
        TransactionalEmailProvider emailProvider,
        TransactionalSmsProvider smsProvider,
        NotificationTemplateService templateService,
        NotificationJobTransactionHelper txHelper,
        ApplicationEventPublisher eventPublisher
    ) {
        this.eventConfigRepository = eventConfigRepository;
        this.donorRegistrationRepository = donorRegistrationRepository;
        this.notificationJobRepository = notificationJobRepository;
        this.notificationProperties = notificationProperties;
        this.emailProvider = emailProvider;
        this.smsProvider = smsProvider;
        this.templateService = templateService;
        this.txHelper = txHelper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public AdminNotificationProviderStatusResponse getProviderStatus() {
        String emailFrom = notificationProperties.getSender().getFromAddress();
        return new AdminNotificationProviderStatusResponse(
            emailProvider.isConfigured(),
            emailProvider.getProviderName(),
            emailFrom == null || emailFrom.isBlank() ? null : emailFrom.trim(),
            smsProvider.isConfigured(),
            smsProvider.providerName(),
            resolveActiveSmsSenderId()
        );
    }

    private String resolveActiveSmsSenderId() {
        if (!smsProvider.isConfigured()) {
            return null;
        }
        String providerSenderId = smsProvider.activeSenderId();
        if (providerSenderId != null && !providerSenderId.isBlank()) {
            return providerSenderId.trim();
        }
        String fallback = notificationProperties.getSms().getSenderId();
        return fallback == null || fallback.isBlank() ? null : fallback.trim();
    }

    @Transactional(readOnly = true)
    public AdminNotificationPreviewResponse previewNotification(
        AdminNotificationPreviewRequest request
    ) {
        EventConfig event = requireEvent();
        NotificationChannel channel = request.channel();
        boolean includeAlreadyNotified = Boolean.TRUE.equals(request.includeAlreadyNotified());
        boolean providerConfigured = isProviderConfigured(channel);
        String providerName = getProviderName(channel);

        EvaluationResult eval = evaluateRecipients(
            event,
            channel,
            request.donorIds(),
            includeAlreadyNotified
        );

        String warningMessage = buildPreviewWarning(event, channel, providerConfigured, eval);
        String sampleRecipientMasked = null;
        String sampleSubject = null;
        String sampleBody = null;
        Integer smsCharCount = null;
        Integer smsSegmentCount = null;

        if (!eval.eligibleEntities().isEmpty()) {
            DonorRegistration sampleDonor = eval.eligibleEntities().get(0);
            sampleRecipientMasked = maskContact(channel, extractContact(channel, sampleDonor));
            if (channel == NotificationChannel.EMAIL) {
                NotificationJob syntheticJob = new NotificationJob();
                syntheticJob.setDonorRegistration(sampleDonor);
                syntheticJob.setNotificationType(NotificationType.APPOINTMENT_CONFIRMED);
                syntheticJob.setAppointmentVersion(resolveAppointmentVersion(sampleDonor));
                NotificationTemplateContent rendered = templateService.render(
                    syntheticJob,
                    "https://example.invalid/tickets/redeem/<one-time-link>",
                    null
                );
                sampleSubject = rendered.subject();
                sampleBody = rendered.plainTextBody();
            } else {
                String smsText = templateService.renderAppointmentSms(sampleDonor);
                sampleBody = smsText;
                smsCharCount = smsText.length();
                smsSegmentCount = templateService.calculateSmsSegments(smsText);
            }
        }

        List<EligibleRecipientPreview> eligiblePreview = eval
            .eligibleEntities()
            .stream()
            .limit(MAX_PREVIEW_ITEMS)
            .map(d ->
                new EligibleRecipientPreview(
                    d.getId(),
                    AdminDonorViewMapper.toRegistrationReference(d.getId()),
                    d.getFullName(),
                    maskContact(channel, extractContact(channel, d)),
                    d.getTimeSlot() == null ? "Unassigned" : d.getTimeSlot().getSlotLabel(),
                    resolveAppointmentVersion(d)
                )
            )
            .toList();

        List<ExcludedRecipientPreview> excludedPreview = eval
            .excludedItems()
            .stream()
            .limit(MAX_PREVIEW_ITEMS)
            .toList();

        return new AdminNotificationPreviewResponse(
            channel,
            NotificationType.APPOINTMENT_CONFIRMED,
            providerConfigured,
            providerName,
            event.getScheduleStatus().name(),
            event.getEventDate(),
            event.getVenue(),
            event.getVenueAddress(),
            event.getTimeZone(),
            warningMessage,
            eval.totalEvaluated(),
            eval.eligibleEntities().size(),
            eval.excludedItems().size(),
            eval.exclusionCounts(),
            sampleRecipientMasked,
            sampleSubject,
            sampleBody,
            smsCharCount,
            smsSegmentCount,
            eligiblePreview,
            excludedPreview
        );
    }

    @Transactional
    public AdminNotificationSendResponse sendNotification(AdminNotificationSendRequest request) {
        EventConfig event = requireEvent();
        if (event.getScheduleStatus() != EventScheduleStatus.CONFIRMED) {
            throw new SlotOperationException(
                HttpStatus.CONFLICT,
                "SCHEDULE_NOT_CONFIRMED",
                "Confirm the event date, venue, and time slots before sending appointment notifications."
            );
        }

        NotificationChannel channel = request.channel();
        boolean forceResend = Boolean.TRUE.equals(request.forceResend());
        boolean providerConfigured = isProviderConfigured(channel);
        String providerName = getProviderName(channel);

        EvaluationResult eval = evaluateRecipients(
            event,
            channel,
            request.donorIds(),
            forceResend
        );

        List<UUID> queuedJobIds = new ArrayList<>();
        Instant now = Instant.now();
        String batchSalt = UUID.randomUUID().toString().substring(0, 8);

        for (DonorRegistration donor : eval.eligibleEntities()) {
            int apptVersion = resolveAppointmentVersion(donor);
            if (donor.getAppointmentVersion() == null || donor.getAppointmentVersion() <= 0) {
                donor.setAppointmentVersion(apptVersion);
                donorRegistrationRepository.save(donor);
            }

            String recipient = resolveCanonicalContact(channel, donor);
            String idempotencyKey = forceResend
                ? "ADMIN:" + channel.name() + ":APPT_CONFIRMED:" + donor.getId() + ":v" + apptVersion + ":r-" + batchSalt
                : "ADMIN:" + channel.name() + ":APPT_CONFIRMED:" + donor.getId() + ":v" + apptVersion;

            NotificationJob job = new NotificationJob();
            job.setDonorRegistration(donor);
            job.setChannel(channel);
            job.setNotificationType(NotificationType.APPOINTMENT_CONFIRMED);
            job.setIdempotencyKey(idempotencyKey);
            job.setRecipient(recipient);
            job.setAppointmentVersion(apptVersion);
            job.setStatus(NotificationStatus.QUEUED);
            job.setProviderName(providerName);
            job.setProviderStatus("QUEUED");
            job.setMaxRetries(notificationProperties.getMaxRetries());
            job.setNextAttemptAt(now);

            NotificationJob saved = notificationJobRepository.save(job);
            queuedJobIds.add(saved.getId());
            eventPublisher.publishEvent(new NotificationQueuedEvent(saved.getId(), channel));
        }

        return new AdminNotificationSendResponse(
            channel,
            providerName,
            providerConfigured,
            queuedJobIds.size(),
            eval.excludedItems().size(),
            eval.exclusionCounts(),
            queuedJobIds
        );
    }

    @Transactional(readOnly = true)
    public AdminNotificationHistoryResponse getHistory(NotificationChannel channelFilter) {
        EventConfig event = requireEvent();
        List<NotificationJob> jobs = notificationJobRepository
            .findByEventIdOrderByCreatedAtDesc(
                event.getId(),
                PageRequest.of(0, MAX_HISTORY_ITEMS)
            )
            .getContent();
        List<NotificationHistoryItem> items = jobs
            .stream()
            .filter(j -> channelFilter == null || j.getChannel() == channelFilter)
            .map(j ->
                new NotificationHistoryItem(
                    j.getId(),
                    j.getDonorRegistration().getId(),
                    AdminDonorViewMapper.toRegistrationReference(j.getDonorRegistration().getId()),
                    j.getDonorRegistration().getFullName(),
                    j.getChannel(),
                    j.getNotificationType(),
                    j.getStatus(),
                    maskContact(j.getChannel(), j.getRecipient()),
                    j.getAppointmentVersion(),
                    j.getProviderName(),
                    j.getProviderStatus(),
                    j.getRetryCount(),
                    j.getCreatedAt(),
                    j.getSentAt(),
                    j.getDeliveredAt(),
                    j.getLastError()
                )
            )
            .toList();
        return new AdminNotificationHistoryResponse(items);
    }

    public boolean confirmDeliveryReceipt(UUID jobId, String providerStatus) {
        return txHelper.confirmDelivered(jobId, providerStatus);
    }

    private EvaluationResult evaluateRecipients(
        EventConfig event,
        NotificationChannel channel,
        List<UUID> donorIds,
        boolean includeAlreadyNotified
    ) {
        List<DonorRegistration> candidates;
        if (donorIds != null && !donorIds.isEmpty()) {
            candidates = donorRegistrationRepository.findByEventIdAndIdInAndStatusNot(
                event.getId(),
                donorIds,
                RegistrationStatus.DELETED
            );
        } else {
            candidates = donorRegistrationRepository.findByEventIdAndStatusAndTimeSlotIsNotNullOrderByCreatedAtAscIdAsc(
                event.getId(),
                RegistrationStatus.CONFIRMED
            );
        }

        List<DonorRegistration> eligible = new ArrayList<>();
        List<ExcludedRecipientPreview> excluded = new ArrayList<>();
        Map<String, Integer> counts = new LinkedHashMap<>();

        for (DonorRegistration donor : candidates) {
            if (donor.isDeleted()) {
                recordExclusion(
                    donor,
                    "DONOR_DELETED",
                    "Donor registration has been deleted.",
                    excluded,
                    counts
                );
                continue;
            }
            if (event.getScheduleStatus() != EventScheduleStatus.CONFIRMED) {
                recordExclusion(
                    donor,
                    "UNCONFIRMED_EVENT",
                    "Event date/venue schedule is still in DRAFT.",
                    excluded,
                    counts
                );
                continue;
            }
            if (
                donor.getStatus() != RegistrationStatus.CONFIRMED
                    && !EnumSet.of(RegistrationStatus.CONFIRMED).contains(donor.getStatus())
            ) {
                recordExclusion(
                    donor,
                    "NOT_CONFIRMED_STATUS",
                    "Donor status is " + donor.getStatus().name() + " (must be CONFIRMED).",
                    excluded,
                    counts
                );
                continue;
            }
            if (donor.getTimeSlot() == null) {
                recordExclusion(
                    donor,
                    "NO_TIME_SLOT",
                    "Donor does not have an assigned time slot.",
                    excluded,
                    counts
                );
                continue;
            }
            if (!donor.isNotificationConsent()) {
                recordExclusion(
                    donor,
                    "NO_NOTIFICATION_CONSENT",
                    "Donor has disabled appointment notifications.",
                    excluded,
                    counts
                );
                continue;
            }

            String canonicalContact = resolveCanonicalContact(channel, donor);
            if (canonicalContact == null) {
                recordExclusion(
                    donor,
                    channel == NotificationChannel.EMAIL ? "MISSING_OR_INVALID_EMAIL" : "MISSING_OR_INVALID_PHONE",
                    channel == NotificationChannel.EMAIL
                        ? "Valid donor email address is missing."
                        : "Valid Sri Lankan mobile number is missing.",
                    excluded,
                    counts
                );
                continue;
            }

            int apptVersion = resolveAppointmentVersion(donor);
            if (!includeAlreadyNotified) {
                boolean alreadySent = notificationJobRepository
                    .existsByDonorRegistrationIdAndChannelAndNotificationTypeAndAppointmentVersionAndStatusIn(
                        donor.getId(),
                        channel,
                        NotificationType.APPOINTMENT_CONFIRMED,
                        apptVersion,
                        ACTIVE_OR_COMPLETED_STATUSES
                    );
                if (alreadySent) {
                    recordExclusion(
                        donor,
                        "ALREADY_NOTIFIED_FOR_VERSION",
                        channel.name() + " confirmation was already sent for appointment v" + apptVersion + ".",
                        excluded,
                        counts
                    );
                    continue;
                }
            }

            eligible.add(donor);
        }

        return new EvaluationResult(candidates.size(), eligible, excluded, counts);
    }

    private void recordExclusion(
        DonorRegistration donor,
        String code,
        String message,
        List<ExcludedRecipientPreview> excluded,
        Map<String, Integer> counts
    ) {
        counts.merge(code, 1, Integer::sum);
        excluded.add(
            new ExcludedRecipientPreview(
                donor.getId(),
                AdminDonorViewMapper.toRegistrationReference(donor.getId()),
                donor.getFullName(),
                code,
                message
            )
        );
    }

    private String buildPreviewWarning(
        EventConfig event,
        NotificationChannel channel,
        boolean providerConfigured,
        EvaluationResult eval
    ) {
        if (event.getScheduleStatus() != EventScheduleStatus.CONFIRMED) {
            return "Schedule is currently DRAFT. Confirm the event schedule before sending notifications.";
        }
        if (!providerConfigured) {
            return channel == NotificationChannel.EMAIL
                ? "SMTP email credentials are not configured; queued email jobs will be marked DELIVERY_DISABLED."
                : "SMS gateway credentials are not configured or SMS_ENABLED is false; queued SMS jobs will be marked DELIVERY_DISABLED.";
        }
        if (eval.eligibleEntities().isEmpty()) {
            return "No eligible confirmed donors are ready for " + channel.name() + " dispatch.";
        }
        return null;
    }

    private boolean isProviderConfigured(NotificationChannel channel) {
        return channel == NotificationChannel.EMAIL
            ? emailProvider.isConfigured()
            : smsProvider.isConfigured();
    }

    private String getProviderName(NotificationChannel channel) {
        return channel == NotificationChannel.EMAIL
            ? emailProvider.getProviderName()
            : smsProvider.providerName();
    }

    private int resolveAppointmentVersion(DonorRegistration donor) {
        Integer ver = donor.getAppointmentVersion();
        return ver == null || ver < 1 ? 1 : ver;
    }

    private String extractContact(NotificationChannel channel, DonorRegistration donor) {
        return channel == NotificationChannel.EMAIL ? donor.getEmail() : donor.getPhone();
    }

    private String resolveCanonicalContact(NotificationChannel channel, DonorRegistration donor) {
        if (channel == NotificationChannel.EMAIL) {
            String email = donor.getEmail();
            return email != null && !email.isBlank() ? email.trim() : null;
        }
        return ConfigurableHttpSmsProvider.normalizeSriLankanE164(donor.getPhone());
    }

    private String maskContact(NotificationChannel channel, String raw) {
        if (raw == null || raw.isBlank()) {
            return "—";
        }
        String trimmed = raw.trim();
        if (channel == NotificationChannel.EMAIL) {
            int at = trimmed.indexOf('@');
            if (at <= 1) {
                return "***";
            }
            return trimmed.charAt(0) + "***" + trimmed.substring(at);
        }
        int len = trimmed.length();
        if (len <= 4) {
            return "***";
        }
        return trimmed.substring(0, Math.min(4, len - 3)) + "***" + trimmed.substring(len - 3);
    }

    private EventConfig requireEvent() {
        return eventConfigRepository
            .findByEditionYear(EVENT_EDITION_YEAR)
            .orElseThrow(() ->
                new EventNotConfiguredException(
                    "Drops of Hope 2027 event configuration does not exist."
                )
            );
    }

    private record EvaluationResult(
        int totalEvaluated,
        List<DonorRegistration> eligibleEntities,
        List<ExcludedRecipientPreview> excludedItems,
        Map<String, Integer> exclusionCounts
    ) {}
}
