package lk.doh.notification;

/**
 * Rendered subject, responsive HTML markup, and plain-text email alternative.
 */
public record NotificationTemplateContent(
    String subject,
    String htmlBody,
    String plainTextBody
) {}

