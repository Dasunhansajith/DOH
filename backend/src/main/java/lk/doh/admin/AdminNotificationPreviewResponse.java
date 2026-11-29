package lk.doh.admin;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationType;

/**
 * Detailed preview shown before admin confirmation of either Send Email or Send SMS.
 */
public record AdminNotificationPreviewResponse(
    NotificationChannel channel,
    NotificationType notificationType,
    boolean providerConfigured,
    String providerName,
    String scheduleStatus,
    LocalDate eventDate,
    String venue,
    String venueAddress,
    String timeZone,
    String warningMessage,
    int totalEvaluatedCount,
    int eligibleCount,
    int excludedCount,
    Map<String, Integer> exclusionBreakdown,
    String sampleRecipientMasked,
    String sampleSubject,
    String sampleBody,
    Integer smsCharacterCount,
    Integer smsSegmentCount,
    List<EligibleRecipientPreview> eligibleRecipients,
    List<ExcludedRecipientPreview> excludedRecipients
) {

    public record EligibleRecipientPreview(
        UUID donorId,
        String registrationReference,
        String fullName,
        String maskedContact,
        String slotLabel,
        int appointmentVersion
    ) {}

    public record ExcludedRecipientPreview(
        UUID donorId,
        String registrationReference,
        String fullName,
        String reasonCode,
        String reasonMessage
    ) {}
}

