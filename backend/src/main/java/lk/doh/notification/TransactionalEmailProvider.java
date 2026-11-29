package lk.doh.notification;

/**
 * Abstraction for transactional email transport providers (SMTP today; Resend, Brevo, SES later).
 */
public interface TransactionalEmailProvider {

    String getProviderName();

    boolean isConfigured();

    EmailSendResult sendEmail(TransactionalEmailMessage message);
}

