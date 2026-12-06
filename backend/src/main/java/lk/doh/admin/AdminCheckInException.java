package lk.doh.admin;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * Domain exception for admin QR scanner verification and check-in confirmation failures.
 */
public class AdminCheckInException extends RuntimeException {

    private final HttpStatus httpStatus;
    private final String errorCode;
    private final Map<String, String> details;

    public AdminCheckInException(HttpStatus httpStatus, String errorCode, String message) {
        this(httpStatus, errorCode, message, null);
    }

    public AdminCheckInException(
        HttpStatus httpStatus,
        String errorCode,
        String message,
        Map<String, String> details
    ) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
        this.details = details;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public Map<String, String> getDetails() {
        return details;
    }
}
