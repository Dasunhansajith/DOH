package lk.doh.notification;

/**
 * Abstraction for transactional SMS gateway integrations.
 */
public interface TransactionalSmsProvider {

    String providerName();

    boolean isConfigured();

    /**
     * Returns the configured public Sender ID for this provider, if applicable.
     */
    default String activeSenderId() {
        return null;
    }

    SmsSendResult sendSms(SmsMessage message) throws SmsDeliveryException;
}
