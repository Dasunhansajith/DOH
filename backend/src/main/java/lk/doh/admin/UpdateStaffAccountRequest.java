package lk.doh.admin;

import jakarta.validation.constraints.Size;

/**
 * Request payload to update a staff account's display name, access role, or active status.
 */
public record UpdateStaffAccountRequest(
    @Size(max = 150, message = "Full name must be 150 characters or fewer.")
    String fullName,
    String role,
    Boolean active
) {}
