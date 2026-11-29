package lk.doh.ticket;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import lk.doh.config.TicketProperties;
import org.springframework.stereotype.Service;

/**
 * Generates cryptographically secure QR ticket tokens and computes one-way SHA-256 hashes.
 */
@Service
public class QrTicketTokenService {

    private static final int MIN_ENTROPY_BYTES = 32;
    private static final java.util.regex.Pattern VALID_TOKEN_PATTERN =
        java.util.regex.Pattern.compile("^[A-Za-z0-9_-]{43,128}$");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Base64.Encoder URL_SAFE_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final HexFormat HEX_FORMAT = HexFormat.of();

    private final TicketProperties ticketProperties;

    public QrTicketTokenService(TicketProperties ticketProperties) {
        this.ticketProperties = ticketProperties;
    }

    /**
     * Generates a random URL-safe Base64 token backed by at least 256 bits of CSPRNG entropy.
     */
    public String generateRawToken() {
        int byteLength = Math.max(MIN_ENTROPY_BYTES, ticketProperties.getTokenByteLength());
        byte[] randomBytes = new byte[byteLength];
        SECURE_RANDOM.nextBytes(randomBytes);
        return URL_SAFE_ENCODER.encodeToString(randomBytes);
    }

    /**
     * Returns the 64-character lowercase SHA-256 hex digest for storage in {@code qr_tickets.token_hash}.
     */
    public String hashToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Ticket token must not be blank.");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HEX_FORMAT.formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 MessageDigest is unavailable.", ex);
        }
    }

    /**
     * Checks whether a candidate URL-safe Base64 token matches expected entropy length and charset.
     */
    public boolean isWellFormedToken(String rawToken) {
        return rawToken != null && VALID_TOKEN_PATTERN.matcher(rawToken.trim()).matches();
    }

    /**
     * Builds the non-PII verification URL encoded inside the donor's QR code.
     */
    public String buildVerificationUrl(String rawToken) {
        return normalizedBaseUrl(rawToken) + "/ticket/verify?token=" + rawToken;
    }

    /**
     * Builds the non-PII expiring one-time redemption URL included in transactional emails.
     */
    public String buildRedemptionUrl(String rawRedemptionToken) {
        return normalizedBaseUrl(rawRedemptionToken) + "/ticket/redeem?code=" + rawRedemptionToken;
    }

    private String normalizedBaseUrl(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Ticket token must not be blank.");
        }
        String baseUrl = ticketProperties.getPublicBaseUrl().trim();
        while (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        return baseUrl;
    }
}

