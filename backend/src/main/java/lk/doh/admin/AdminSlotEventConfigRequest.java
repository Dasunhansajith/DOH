package lk.doh.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Request body for saving draft or confirmed campaign event schedule details.
 */
public record AdminSlotEventConfigRequest(
    @NotBlank(message = "Event name is required.") String eventName,
    LocalDate eventDate,
    String venue,
    String venueAddress,
    LocalTime startTime,
    LocalTime endTime,
    String timeZone,
    @Min(value = 10, message = "Slot duration must be at least 10 minutes.")
    @Max(value = 240, message = "Slot duration must not exceed 240 minutes.")
    Integer slotDurationMinutes,
    @Min(value = 1, message = "Default slot capacity must be at least 1 donor.")
    @Max(value = 500, message = "Default slot capacity must not exceed 500 donors.")
    Integer defaultSlotCapacity
) {}

