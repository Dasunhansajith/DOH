package lk.doh.notification;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Coordinates safe claim -> SMTP send -> state transition without leaking donor emails or tokens.
 */
@Service
public class EmailNotificationDispatchService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationDispatchService.class);

    private final NotificationJobTransactionHelper txHelper;
    private final TransactionalEmailProvider emailProvider;

    public EmailNotificationDispatchService(
        NotificationJobTransactionHelper txHelper,
        TransactionalEmailProvider emailProvider
    ) {
        this.txHelper = txHelper;
        this.emailProvider = emailProvider;
    }

    public void dispatchJob(UUID jobId) {
        NotificationJobTransactionHelper.PreparedEmailDispatch prepared;
        try {
            prepared = txHelper.claimAndPrepare(jobId);
        } catch (Exception ex) {
            log.error(
                "Failed preparing notification jobId={} reason={}",
                jobId,
                ex.getClass().getSimpleName()
            );
            return;
        }

        if (prepared == null) {
            return;
        }
        if (prepared.disabled()) {
            log.info(
                "Skipped outbound email delivery for jobId={} because email provider is disabled or unconfigured.",
                jobId
            );
            return;
        }

        try {
            EmailSendResult result = emailProvider.sendEmail(prepared.message());
            txHelper.markSent(jobId, result);
            log.info(
                "Delivered email notification jobId={} provider={}",
                jobId,
                result.providerName()
            );
        } catch (EmailDeliveryException ex) {
            log.warn(
                "Email delivery failed for jobId={} retryable={} reason={}",
                jobId,
                ex.isRetryable(),
                ex.getMessage()
            );
            txHelper.recordFailure(jobId, ex.getMessage(), ex.isRetryable());
        } catch (Exception ex) {
            log.error(
                "Unexpected error delivering email jobId={} type={}",
                jobId,
                ex.getClass().getSimpleName()
            );
            txHelper.recordFailure(
                jobId,
                "Unexpected mail delivery error (" + ex.getClass().getSimpleName() + ").",
                true
            );
        }
    }
}

