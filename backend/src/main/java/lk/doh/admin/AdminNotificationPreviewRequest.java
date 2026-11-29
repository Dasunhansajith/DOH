package lk.doh.admin;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import lk.doh.entity.NotificationChannel;

/**
 * Request payload for previewing outbound appointment confirmation Email or SMS dispatch.
 */
public record AdminNotificationPreviewRequest(
    @NotNull NotificationChannel channel,
    List<UUID> donorIds,
    Boolean includeAlreadyNotified
) {}

