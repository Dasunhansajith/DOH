package lk.doh.admin;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lk.doh.entity.CheckInMethod;

/**
 * Explicit staff confirmation request to check in a verified donor.
 */
public record AdminCheckInConfirmRequest(
    @NotNull(message = "Donor registration ID is required.") UUID registrationId,
    UUID ticketId,
    CheckInMethod checkInMethod
) {}
