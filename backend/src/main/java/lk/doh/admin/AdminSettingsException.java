package lk.doh.admin;

import org.springframework.http.HttpStatus;

/**
 * Domain/security exception raised for invalid or conflicting admin settings operations.
 */
public class AdminSettingsException extends RuntimeException {

    private final HttpStatus httpStatus;
    private final String errorCode;

    public AdminSettingsException(HttpStatus httpStatus, String errorCode, String message) {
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
