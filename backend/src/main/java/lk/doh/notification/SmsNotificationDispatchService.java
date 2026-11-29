package lk.doh.notification;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Coordinates safe claim -> SMS gateway send -> job state transition without logging donor phone
 * numbers or gateway credentials.
 */
@Service
public class SmsNotificationDispatchService {

    private static final Logger log = LoggerFactory.getLogger(SmsNotificationDispatchService.class);

    private final NotificationJobTransactionHelper txHelper;
    private final TransactionalSmsProvider smsProvider;

    public SmsNotificationDispatchService(
        NotificationJobTransactionHelper txHelper,
        TransactionalSmsProvider smsProvider
    ) {
        this.txHelper = txHelper;
        this.smsProvider = smsProvider;
    }

    public void dispatchJob(UUID jobId) {
        NotificationJobTransactionHelper.PreparedSmsDispatch prepared;
        try {
            prepared = txHelper.claimAndPrepareSms(jobId);
        } catch (Exception ex) {
            log.error(
                "Failed preparing SMS notification jobId={} reason={}",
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
                "Skipped outbound SMS delivery for jobId={} because SMS gateway is disabled or unconfigured.",
                jobId
            );
            return;
        }

        try {
            SmsSendResult result = smsProvider.sendSms(prepared.message());
            txHelper.markSmsSent(jobId, result);
            log.info(
                "Submitted SMS notification jobId={} provider={}",
                jobId,
                result.providerName()
            );
        } catch (SmsDeliveryException ex) {
            log.warn(
                "SMS delivery failed for jobId={} retryable={} reason={}",
                jobId,
                ex.isRetryable(),
                ex.getMessage()
            );
            txHelper.recordFailure(jobId, ex.getMessage(), ex.isRetryable());
        } catch (Exception ex) {
            log.error(
                "Unexpected error delivering SMS jobId={} type={}",
                jobId,
                ex.getClass().getSimpleName()
            );
            txHelper.recordFailure(
                jobId,
                "Unexpected SMS delivery error (" + ex.getClass().getSimpleName() + ").",
                true
            );
        }
    }
}

