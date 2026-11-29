package lk.doh.admin;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import lk.doh.entity.NotificationChannel;

/**
 * Explicit admin command to queue and dispatch Email or SMS appointment confirmations.
 */
public record AdminNotificationSendRequest(
    @NotNull NotificationChannel channel,
    List<UUID> donorIds,
    Boolean forceResend
) {}

