package lk.doh.notification;

/**
 * Abstraction for transactional SMS gateway integrations.
 */
public interface TransactionalSmsProvider {

    String providerName();

    boolean isConfigured();

    SmsSendResult sendSms(SmsMessage message) throws SmsDeliveryException;
}

