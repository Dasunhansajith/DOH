package lk.doh.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Request payload for updating campaign event details and public contact settings without
 * duplicating {@code event_config} records or displacing assigned donors.
 */
public record UpdateEventSettingsRequest(
    @NotBlank(message = "Event name is required.")
    @Size(max = 150, message = "Event name must be 150 characters or fewer.")
    String eventName,
    LocalDate eventDate,
    LocalTime startTime,
    LocalTime endTime,
    @Size(max = 255, message = "Venue name must be 255 characters or fewer.")
    String venue,
    @Size(max = 500, message = "Venue address must be 500 characters or fewer.")
    String venueAddress,
    @Size(max = 60, message = "Time zone must be 60 characters or fewer.")
    String timeZone,
    @Email(message = "Please enter a valid public contact email address.")
    @Size(max = 254, message = "Public contact email must be 254 characters or fewer.")
    String publicContactEmail,
    @Size(max = 40, message = "Public contact phone must be 40 characters or fewer.")
    String publicContactPhone,
    @Size(max = 2000, message = "Campaign notes must be 2000 characters or fewer.")
    String notes
) {}
