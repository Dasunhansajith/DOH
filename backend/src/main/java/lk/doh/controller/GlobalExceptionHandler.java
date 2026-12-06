package lk.doh.controller;

import java.nio.file.InvalidPathException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import lk.doh.admin.AdminAuthenticationFailedException;
import lk.doh.admin.AdminCheckInException;
import lk.doh.admin.AdminDonorDeletionException;
import lk.doh.admin.AdminSettingsException;
import lk.doh.admin.DonorNotFoundException;
import lk.doh.admin.GoogleSheetsExportException;
import lk.doh.admin.SlotOperationException;
import lk.doh.dto.ApiErrorResponse;
import lk.doh.exception.DuplicateRegistrationException;
import lk.doh.exception.EligibilityPolicyException;
import lk.doh.exception.EventNotConfiguredException;
import lk.doh.exception.InvalidRegistrationInputException;
import lk.doh.exception.NoAvailableSlotsException;
import lk.doh.exception.RegistrationClosedException;
import lk.doh.ticket.InvalidTicketRedemptionException;
import lk.doh.ticket.InvalidTicketTokenException;
import lk.doh.ticket.QrTicketGenerationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleBeanValidation(
        MethodArgumentNotValidException ex
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        return buildResponse(
            HttpStatus.BAD_REQUEST,
            "VALIDATION_ERROR",
            "One or more registration fields are invalid.",
            fieldErrors
        );
    }

    @ExceptionHandler(InvalidRegistrationInputException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidInput(
        InvalidRegistrationInputException ex
    ) {
        return buildResponse(
            HttpStatus.BAD_REQUEST,
            "VALIDATION_ERROR",
            ex.getMessage(),
            ex.getFieldErrors()
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableJson(
        HttpMessageNotReadableException ex
    ) {
        return buildResponse(
            HttpStatus.BAD_REQUEST,
            "MALFORMED_REQUEST",
            "Request body is invalid or contains unsupported field values.",
            null
        );
    }

    @ExceptionHandler(EventNotConfiguredException.class)
    public ResponseEntity<ApiErrorResponse> handleEventMissing(EventNotConfiguredException ex) {
        return buildResponse(HttpStatus.NOT_FOUND, "EVENT_NOT_CONFIGURED", ex.getMessage(), null);
    }

    @ExceptionHandler(DuplicateRegistrationException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicate(DuplicateRegistrationException ex) {
        return buildResponse(
            HttpStatus.CONFLICT,
            "DUPLICATE_REGISTRATION",
            ex.getMessage(),
            null
        );
    }

    @ExceptionHandler(NoAvailableSlotsException.class)
    public ResponseEntity<ApiErrorResponse> handleNoSlots(NoAvailableSlotsException ex) {
        return buildResponse(HttpStatus.CONFLICT, "NO_AVAILABLE_SLOTS", ex.getMessage(), null);
    }

    @ExceptionHandler(RegistrationClosedException.class)
    public ResponseEntity<ApiErrorResponse> handleClosed(RegistrationClosedException ex) {
        return buildResponse(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "REGISTRATION_CLOSED",
            ex.getMessage(),
            null
        );
    }

    @ExceptionHandler(EligibilityPolicyException.class)
    public ResponseEntity<ApiErrorResponse> handleEligibility(EligibilityPolicyException ex) {
        return buildResponse(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "ELIGIBILITY_RESTRICTION",
            ex.getMessage(),
            null
        );
    }

    @ExceptionHandler(AdminAuthenticationFailedException.class)
    public ResponseEntity<ApiErrorResponse> handleAdminAuthFailed(
        AdminAuthenticationFailedException ex
    ) {
        return buildNoStoreTicketError(
            HttpStatus.UNAUTHORIZED,
            "INVALID_CREDENTIALS",
            ex.getMessage()
        );
    }

    @ExceptionHandler(DonorNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleDonorNotFound(DonorNotFoundException ex) {
        return buildNoStoreTicketError(HttpStatus.NOT_FOUND, "DONOR_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(GoogleSheetsExportException.class)
    public ResponseEntity<ApiErrorResponse> handleGoogleSheetsExport(
        GoogleSheetsExportException ex
    ) {
        return buildNoStoreTicketError(ex.getHttpStatus(), ex.getErrorCode(), ex.getMessage());
    }

    @ExceptionHandler(SlotOperationException.class)
    public ResponseEntity<ApiErrorResponse> handleSlotOperation(SlotOperationException ex) {
        return buildNoStoreTicketError(ex.getHttpStatus(), ex.getErrorCode(), ex.getMessage());
    }

    @ExceptionHandler(AdminSettingsException.class)
    public ResponseEntity<ApiErrorResponse> handleAdminSettings(AdminSettingsException ex) {
        return buildNoStoreTicketError(ex.getHttpStatus(), ex.getErrorCode(), ex.getMessage());
    }

    @ExceptionHandler(AdminCheckInException.class)
    public ResponseEntity<ApiErrorResponse> handleAdminCheckIn(AdminCheckInException ex) {
        ApiErrorResponse body = new ApiErrorResponse(
            Instant.now(),
            ex.getHttpStatus().value(),
            ex.getHttpStatus().getReasonPhrase(),
            ex.getErrorCode(),
            ex.getMessage(),
            ex.getDetails()
        );
        return ResponseEntity.status(ex.getHttpStatus())
            .cacheControl(CacheControl.noStore().mustRevalidate())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .header("X-Content-Type-Options", "nosniff")
            .header("Referrer-Policy", "no-referrer")
            .body(body);
    }

    @ExceptionHandler(AdminDonorDeletionException.class)
    public ResponseEntity<ApiErrorResponse> handleAdminDonorDeletion(
        AdminDonorDeletionException ex
    ) {
        ApiErrorResponse body = new ApiErrorResponse(
            Instant.now(),
            ex.getHttpStatus().value(),
            ex.getHttpStatus().getReasonPhrase(),
            ex.getErrorCode(),
            ex.getMessage(),
            null
        );
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(ex.getHttpStatus())
            .cacheControl(CacheControl.noStore().mustRevalidate())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .header("X-Content-Type-Options", "nosniff")
            .header("Referrer-Policy", "no-referrer");
        if (ex.getRetryAfterSeconds() != null && ex.getRetryAfterSeconds() > 0L) {
            builder.header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()));
        }
        return builder.body(body);
    }

    @ExceptionHandler(InvalidPathException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidPath(InvalidPathException ex) {
        return buildNoStoreTicketError(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "CONFIGURATION_ERROR",
            "Configured filesystem path is invalid."
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        String rawMsg = ex.getMessage();
        String safeMessage =
            rawMsg == null
                    || rawMsg.isBlank()
                    || rawMsg.contains("{")
                    || rawMsg.toLowerCase(Locale.ROOT).contains("private_key")
                    || rawMsg.toLowerCase(Locale.ROOT).contains("service_account")
                ? "Invalid request argument or server configuration."
                : rawMsg;
        return buildNoStoreTicketError(HttpStatus.BAD_REQUEST, "INVALID_FILTER", safeMessage);
    }

    @ExceptionHandler(InvalidTicketTokenException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidTicketToken(
        InvalidTicketTokenException ex
    ) {
        return buildNoStoreTicketError(ex.getHttpStatus(), "INVALID_TICKET", ex.getMessage());
    }

    @ExceptionHandler(InvalidTicketRedemptionException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidTicketRedemption(
        InvalidTicketRedemptionException ex
    ) {
        return buildNoStoreTicketError(ex.getHttpStatus(), "INVALID_REDEMPTION", ex.getMessage());
    }

    private ResponseEntity<ApiErrorResponse> buildNoStoreTicketError(
        HttpStatus status,
        String code,
        String message
    ) {
        ApiErrorResponse body = new ApiErrorResponse(
            Instant.now(),
            status.value(),
            status.getReasonPhrase(),
            code,
            message,
            null
        );
        return ResponseEntity.status(status)
            .cacheControl(CacheControl.noStore().mustRevalidate())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .header("X-Content-Type-Options", "nosniff")
            .header("Referrer-Policy", "no-referrer")
            .body(body);
    }

    @ExceptionHandler(QrTicketGenerationException.class)
    public ResponseEntity<ApiErrorResponse> handleTicketGenerationFailure(
        QrTicketGenerationException ex
    ) {
        log.error("QR ticket generation failed: {}", ex.getMessage());
        return buildResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "TICKET_GENERATION_FAILED",
            "Unable to issue your donor QR ticket right now. Please try submitting your registration again.",
            null
        );
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(NoResourceFoundException ex) {
        return buildNoStoreTicketError(
            HttpStatus.NOT_FOUND,
            "ENDPOINT_NOT_FOUND",
            "Requested API endpoint was not found."
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex) {
        log.error("Unhandled exception type={}", ex.getClass().getSimpleName());
        return buildResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "INTERNAL_ERROR",
            "An unexpected server error occurred. Please try again later.",
            null
        );
    }

    private ResponseEntity<ApiErrorResponse> buildResponse(
        HttpStatus status,
        String code,
        String message,
        Map<String, String> fieldErrors
    ) {
        ApiErrorResponse body = new ApiErrorResponse(
            Instant.now(),
            status.value(),
            status.getReasonPhrase(),
            code,
            message,
            fieldErrors
        );
        return ResponseEntity.status(status).body(body);
    }
}
