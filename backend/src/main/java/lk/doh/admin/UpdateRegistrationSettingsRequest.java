package lk.doh.admin;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Request payload for toggling donor registration availability, setting an optional UTC deadline,
 * and publishing an optional announcement on the registration page.
 */
public record UpdateRegistrationSettingsRequest(
    @NotNull(message = "Registration open state is required.")
    Boolean registrationOpen,
    Instant registrationDeadline,
    @Size(max = 1000, message = "Registration announcement must be 1000 characters or fewer.")
    String registrationAnnouncement
) {}
