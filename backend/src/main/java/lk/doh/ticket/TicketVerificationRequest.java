package lk.doh.ticket;

/**
 * Request body for read-only QR ticket verification. Never echoed or logged.
 */
public record TicketVerificationRequest(String token) {

    @Override
    public String toString() {
        return "TicketVerificationRequest[token=[REDACTED]]";
    }
}
