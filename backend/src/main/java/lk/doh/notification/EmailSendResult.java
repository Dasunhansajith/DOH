package lk.doh.notification;

/**
 * Provider delivery receipt containing provider name and safe external message identifier.
 */
public record EmailSendResult(String providerName, String providerMessageId) {}

