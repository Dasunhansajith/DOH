package lk.doh.admin;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationStatus;
import lk.doh.entity.NotificationType;

/**
 * Admin notification delivery history view containing masked donor contact details and safe
 * provider tracking states.
 */
public record AdminNotificationHistoryResponse(List<NotificationHistoryItem> items) {

    public record NotificationHistoryItem(
        UUID jobId,
        UUID donorId,
        String registrationReference,
        String donorName,
        NotificationChannel channel,
        NotificationType notificationType,
        NotificationStatus status,
        String maskedRecipient,
        Integer appointmentVersion,
        String providerName,
        String providerStatus,
        Integer retryCount,
        Instant createdAt,
        Instant sentAt,
        Instant deliveredAt,
        String lastError
    ) {}
}

