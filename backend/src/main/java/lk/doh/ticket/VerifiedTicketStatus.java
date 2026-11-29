package lk.doh.ticket;

/**
 * Public, read-only verification states derived from persisted ticket, expiry, and registration records.
 */
public enum VerifiedTicketStatus {
    VALID,
    CHECKED_IN,
    CANCELLED,
    EXPIRED
}

