package lk.doh.ticket;

import org.springframework.http.HttpStatus;

/**
 * Generic exception for invalid, expired, locked, or already-redeemed email QR ticket links.
 */
public class InvalidTicketRedemptionException extends RuntimeException {

    private final HttpStatus httpStatus;

    public InvalidTicketRedemptionException(HttpStatus httpStatus, String message) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}

