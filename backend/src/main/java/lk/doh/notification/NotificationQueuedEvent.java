package lk.doh.notification;

import java.util.UUID;
import lk.doh.entity.NotificationChannel;

/**
 * Domain event published inside a registration or update transaction so outbound dispatch runs
 * strictly after transaction commit.
 */
public record NotificationQueuedEvent(UUID notificationJobId, NotificationChannel channel) {

    public NotificationQueuedEvent(UUID notificationJobId) {
        this(notificationJobId, NotificationChannel.EMAIL);
    }
}
