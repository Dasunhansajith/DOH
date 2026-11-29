package lk.doh.notification;

/**
 * Safe, sanitized SMS provider failure classifying whether retry backoff should apply.
 */
public class SmsDeliveryException extends RuntimeException {

    private final boolean retryable;

    public SmsDeliveryException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public SmsDeliveryException(String message, Throwable cause, boolean retryable) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}

