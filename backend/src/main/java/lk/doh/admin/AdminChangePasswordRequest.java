package lk.doh.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Step-up password change request requiring current-password verification.
 */
public record AdminChangePasswordRequest(
    @NotBlank(message = "Current password is required.")
    @Size(max = 200, message = "Password exceeds maximum length.")
    String currentPassword,
    @NotBlank(message = "New password is required.")
    @Size(min = 12, max = 200, message = "New password must be between 12 and 200 characters.")
    String newPassword,
    @NotBlank(message = "Please confirm your new password.")
    @Size(max = 200, message = "Password exceeds maximum length.")
    String confirmPassword
) {}
