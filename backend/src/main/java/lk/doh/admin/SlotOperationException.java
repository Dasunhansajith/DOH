package lk.doh.admin;

import org.springframework.http.HttpStatus;

/**
 * Domain exception for invalid schedule confirmations, slot generation, capacity edits,
 * or batch allocation preconditions.
 */
public class SlotOperationException extends RuntimeException {

    private final HttpStatus httpStatus;
    private final String errorCode;

    public SlotOperationException(HttpStatus httpStatus, String errorCode, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getErrorCode() {
        return errorCode;
    }
}

