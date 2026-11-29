package lk.doh.notification;

/**
 * Outbound SMS message payload containing recipient phone number, rendered body, and reference.
 */
public record SmsMessage(String toPhoneNumber, String text, String reference) {}

