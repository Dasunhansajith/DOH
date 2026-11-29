package lk.doh.notification;

import lk.doh.config.NotificationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled reminder trigger. Remains dormant whenever the official campaign date is unconfigured.
 */
@Component
public class DonationReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(DonationReminderScheduler.class);

    private final CampaignNotificationLifecycleService lifecycleService;
    private final NotificationProperties notificationProperties;

    public DonationReminderScheduler(
        CampaignNotificationLifecycleService lifecycleService,
        NotificationProperties notificationProperties
    ) {
        this.lifecycleService = lifecycleService;
        this.notificationProperties = notificationProperties;
    }

    @Scheduled(cron = "${app.notification.reminder-cron:0 0 8 * * *}", zone = "Asia/Colombo")
    public void triggerScheduledReminders() {
        if (!notificationProperties.isSchedulerEnabled()) {
            return;
        }
        int queued = lifecycleService.scheduleDueDonationReminders(null);
        if (queued > 0) {
            log.info("Queued {} donation reminder email notification(s)", queued);
        }
    }
}

