package lk.doh.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload sent when admin staff scan a QR code or manually enter a ticket/registration code.
 */
public record AdminTicketScanVerifyRequest(
    @NotBlank(message = "Ticket code or QR token is required.")
    @Size(max = 512, message = "Scanned ticket value must not exceed 512 characters.")
    String qrValue
) {}
