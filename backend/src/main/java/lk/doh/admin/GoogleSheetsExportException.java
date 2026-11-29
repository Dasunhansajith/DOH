package lk.doh.admin;

import org.springframework.http.HttpStatus;

/**
 * Raised when Google Sheets export is unconfigured, rate-limited, or rejected by Google APIs.
 */
public class GoogleSheetsExportException extends RuntimeException {

    private final HttpStatus httpStatus;
    private final String errorCode;

    public GoogleSheetsExportException(HttpStatus httpStatus, String errorCode, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
    }

    public GoogleSheetsExportException(
        HttpStatus httpStatus,
        String errorCode,
        String message,
        Throwable cause
    ) {
        super(message, cause);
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

