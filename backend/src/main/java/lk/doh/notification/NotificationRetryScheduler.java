package lk.doh.notification;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lk.doh.config.NotificationProperties;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationStatus;
import lk.doh.repository.NotificationJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Polls due pending email notification jobs, recovers stale in-flight locks, and exposes
 * aggregate delivery status counts for operational monitoring.
 */
@Component
public class NotificationRetryScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationRetryScheduler.class);
    private static final long STALE_LOCK_SECONDS = 300;

    private final NotificationJobRepository notificationJobRepository;
    private final NotificationJobTransactionHelper txHelper;
    private final EmailNotificationDispatchService emailDispatchService;
    private final SmsNotificationDispatchService smsDispatchService;
    private final NotificationProperties notificationProperties;

    public NotificationRetryScheduler(
        NotificationJobRepository notificationJobRepository,
        NotificationJobTransactionHelper txHelper,
        EmailNotificationDispatchService emailDispatchService,
        SmsNotificationDispatchService smsDispatchService,
        NotificationProperties notificationProperties
    ) {
        this.notificationJobRepository = notificationJobRepository;
        this.txHelper = txHelper;
        this.emailDispatchService = emailDispatchService;
        this.smsDispatchService = smsDispatchService;
        this.notificationProperties = notificationProperties;
    }

    @Scheduled(
        initialDelayString = "${app.notification.retry-initial-delay-ms:30000}",
        fixedDelayString = "${app.notification.retry-poll-interval-ms:30000}"
    )
    public void pollAndRetryDueEmailJobs() {
        if (!notificationProperties.isSchedulerEnabled()) {
            return;
        }
        processDueRetries();
    }

    public int processDueRetries() {
        recoverStaleProcessingJobs();
        Instant now = Instant.now();
        int batchSize = Math.max(1, notificationProperties.getRetryBatchSize());
        List<NotificationJob> dueJobs = notificationJobRepository.findDueJobs(
            List.of(NotificationStatus.PENDING, NotificationStatus.QUEUED),
            now,
            PageRequest.of(0, batchSize)
        );
        for (NotificationJob job : dueJobs) {
            if (job.getChannel() == NotificationChannel.SMS) {
                smsDispatchService.dispatchJob(job.getId());
            } else {
                emailDispatchService.dispatchJob(job.getId());
            }
        }
        return dueJobs.size();
    }

    public int recoverStaleProcessingJobs() {
        int recovered = txHelper.recoverStaleProcessingJobs(
            Instant.now().minusSeconds(STALE_LOCK_SECONDS)
        );
        if (recovered > 0) {
            log.warn("Recovered {} stale PROCESSING email notification jobs", recovered);
        }
        return recovered;
    }

    @Transactional(readOnly = true)
    public Map<NotificationStatus, Long> getEmailQueueMetrics() {
        Map<NotificationStatus, Long> metrics = new EnumMap<>(NotificationStatus.class);
        for (NotificationStatus status : NotificationStatus.values()) {
            metrics.put(
                status,
                notificationJobRepository.countByChannelAndStatus(NotificationChannel.EMAIL, status)
            );
        }
        return metrics;
    }
}

