package lk.doh.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload to provision a new organizer or QR scanner staff account.
 */
public record CreateStaffAccountRequest(
    @NotBlank(message = "Staff email is required.")
    @Email(message = "Please provide a valid email address.")
    @Size(max = 254, message = "Email must be 254 characters or fewer.")
    String email,
    @NotBlank(message = "Full name is required.")
    @Size(max = 150, message = "Full name must be 150 characters or fewer.")
    String fullName,
    @NotBlank(message = "Access role is required.")
    String role,
    @NotBlank(message = "Temporary password is required.")
    @Size(min = 12, max = 200, message = "Password must be at least 12 characters.")
    String temporaryPassword,
    Boolean active
) {}
