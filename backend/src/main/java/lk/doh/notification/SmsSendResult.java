package lk.doh.notification;

/**
 * Provider acceptance receipt returned upon SMS gateway submission.
 */
public record SmsSendResult(String providerName, String providerMessageId, String providerStatus) {}

