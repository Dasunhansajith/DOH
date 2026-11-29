package lk.doh.admin;

/**
 * Safe configuration status summary for admin Email and SMS dispatch controls.
 * Never exposes SMTP credentials, API keys, or gateway endpoints.
 */
public record AdminNotificationProviderStatusResponse(
    boolean emailConfigured,
    String emailProviderName,
    String emailSenderAddress,
    boolean smsConfigured,
    String smsProviderName,
    String smsSenderId
) {}

