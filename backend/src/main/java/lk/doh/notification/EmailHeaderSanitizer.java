package lk.doh.notification;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;

/**
 * Guards SMTP/email headers against CR/LF/NUL injection and malformed addresses.
 */
public final class EmailHeaderSanitizer {

    private EmailHeaderSanitizer() {}

    public static String requireSafeHeaderValue(String rawValue, String fieldName) {
        if (rawValue == null) {
            throw new EmailDeliveryException(fieldName + " must not be null.", false);
        }
        String trimmed = rawValue.trim();
        if (trimmed.isEmpty()) {
            throw new EmailDeliveryException(fieldName + " must not be blank.", false);
        }
        if (containsControlChars(trimmed)) {
            throw new EmailDeliveryException(
                "Rejected unsafe control characters in email header: " + fieldName,
                false
            );
        }
        return trimmed;
    }

    public static String requireValidEmailAddress(String rawAddress, String fieldName) {
        String safe = requireSafeHeaderValue(rawAddress, fieldName);
        try {
            InternetAddress parsed = new InternetAddress(safe, true);
            parsed.validate();
            return parsed.getAddress();
        } catch (AddressException ex) {
            throw new EmailDeliveryException(
                "Invalid email address syntax for " + fieldName + ".",
                false,
                ex
            );
        }
    }

    private static boolean containsControlChars(String value) {
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == '\r' || ch == '\n' || ch == '\0') {
                return true;
            }
        }
        return false;
    }
}

