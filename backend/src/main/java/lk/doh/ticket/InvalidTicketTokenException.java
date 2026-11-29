package lk.doh.ticket;

import org.springframework.http.HttpStatus;

/**
 * Generic exception thrown when a QR verification token is malformed, missing, or unknown.
 * Avoids revealing whether a failure came from token format checks or non-existent hashes.
 */
public class InvalidTicketTokenException extends RuntimeException {

    private final HttpStatus httpStatus;

    public InvalidTicketTokenException(HttpStatus httpStatus) {
        super(
            "This QR ticket could not be verified. Please scan the original QR pass or contact event organizers."
        );
        this.httpStatus = httpStatus;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}

