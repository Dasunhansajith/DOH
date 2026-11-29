package lk.doh.admin;

/**
 * Thrown when an admin requests a donor registration record that does not exist for the active event.
 */
public class DonorNotFoundException extends RuntimeException {

    public DonorNotFoundException(String message) {
        super(message);
    }
}

