package lk.doh.notification;

/**
 * Outbound transactional email message carrying both HTML and plain-text alternatives.
 */
public record TransactionalEmailMessage(
    String toEmail,
    String subject,
    String htmlBody,
    String plainTextBody
) {

    @Override
    public String toString() {
        return "TransactionalEmailMessage[toEmail=[REDACTED], subject=" + subject + "]";
    }
}

