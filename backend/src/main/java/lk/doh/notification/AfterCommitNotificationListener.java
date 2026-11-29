package lk.doh.notification;

import lk.doh.entity.NotificationChannel;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Triggers asynchronous notification dispatch strictly AFTER the originating DB transaction commits.
 * Rolled-back registrations or updates never dispatch emails or SMS messages.
 */
@Component
public class AfterCommitNotificationListener {

    private final EmailNotificationDispatchService emailDispatchService;
    private final SmsNotificationDispatchService smsDispatchService;

    public AfterCommitNotificationListener(
        EmailNotificationDispatchService emailDispatchService,
        SmsNotificationDispatchService smsDispatchService
    ) {
        this.emailDispatchService = emailDispatchService;
        this.smsDispatchService = smsDispatchService;
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNotificationQueued(NotificationQueuedEvent event) {
        if (event.channel() == NotificationChannel.SMS) {
            smsDispatchService.dispatchJob(event.notificationJobId());
        } else {
            emailDispatchService.dispatchJob(event.notificationJobId());
        }
    }
}

