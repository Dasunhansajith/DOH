package lk.doh.ticket;

/**
 * Thrown when QR ticket creation fails so the surrounding registration transaction rolls back.
 */
public class QrTicketGenerationException extends RuntimeException {

    public QrTicketGenerationException(String message) {
        super(message);
    }

    public QrTicketGenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}

