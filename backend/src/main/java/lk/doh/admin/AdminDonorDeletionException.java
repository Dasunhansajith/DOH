package lk.doh.admin;

import org.springframework.http.HttpStatus;

/**
 * Exception raised during authenticated donor deletion workflows with safe error codes and optional
 * lockout retry duration.
 */
public class AdminDonorDeletionException extends RuntimeException {

    private final HttpStatus httpStatus;
    private final String errorCode;
    private final Long retryAfterSeconds;

    public AdminDonorDeletionException(
        HttpStatus httpStatus,
        String errorCode,
        String message
    ) {
        this(httpStatus, errorCode, message, null);
    }

    public AdminDonorDeletionException(
        HttpStatus httpStatus,
        String errorCode,
        String message,
        Long retryAfterSeconds
    ) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public Long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
