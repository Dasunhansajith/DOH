package lk.doh.admin;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Step-up re-authentication payload required to soft-delete a donor registration.
 */
public record AdminDeleteDonorRequest(
    @NotBlank(message = "Your admin password is required to confirm deletion.")
    @Size(max = 200, message = "Password exceeds maximum allowed length.")
    String password,
    @NotNull(message = "Please confirm the deletion acknowledgement.")
    @AssertTrue(
        message =
            "You must acknowledge that deletion invalidates the QR ticket and removes the registration."
    )
    Boolean acknowledged
) {}
