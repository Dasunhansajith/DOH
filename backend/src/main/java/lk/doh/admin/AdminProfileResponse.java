package lk.doh.admin;

import java.time.Instant;
import java.util.UUID;

/**
 * Authenticated organizer profile returned to the admin dashboard (excludes password hashes).
 */
public record AdminProfileResponse(
    UUID id,
    String email,
    String fullName,
    String role,
    String accessLevel,
    Instant lastLoginAt
) {}
