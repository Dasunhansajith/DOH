package lk.doh.admin;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import lk.doh.entity.NotificationChannel;

/**
 * Result of an explicit admin Send Email or Send SMS confirmation command.
 */
public record AdminNotificationSendResponse(
    NotificationChannel channel,
    String providerName,
    boolean providerConfigured,
    int queuedCount,
    int skippedCount,
    Map<String, Integer> skippedBreakdown,
    List<UUID> queuedJobIds
) {}

