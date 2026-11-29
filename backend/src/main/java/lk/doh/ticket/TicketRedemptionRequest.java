package lk.doh.ticket;

/**
 * Request payload for expiring one-time QR ticket redemption with recipient verification.
 */
public record TicketRedemptionRequest(String code, String email) {

    @Override
    public String toString() {
        return "TicketRedemptionRequest[code=[REDACTED], email=[REDACTED]]";
    }
}

