package lk.doh.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Admin login credentials payload. Overrides {@code toString} to avoid credential logging.
 */
public record AdminLoginRequest(
    @NotBlank(message = "Email address is required.")
    @Email(message = "Please enter a valid email address.")
    String email,
    @NotBlank(message = "Password is required.") String password
) {

    @Override
    public String toString() {
        return "AdminLoginRequest[email=[REDACTED], password=[REDACTED]]";
    }
}

