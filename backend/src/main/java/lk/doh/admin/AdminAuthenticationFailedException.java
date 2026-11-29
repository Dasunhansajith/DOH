package lk.doh.admin;

/**
 * Generic authentication error thrown when admin email/password validation fails.
 */
public class AdminAuthenticationFailedException extends RuntimeException {

    public AdminAuthenticationFailedException() {
        super("Invalid email address or password.");
    }
}

