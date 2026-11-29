package lk.doh.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request to safely update an individual time slot's capacity or active flag.
 */
public record UpdateSlotCapacityRequest(
    @NotNull(message = "Capacity is required.")
    @Min(value = 1, message = "Capacity must be at least 1 donor.")
    @Max(value = 500, message = "Capacity must not exceed 500 donors.")
    Integer capacity,
    Boolean active
) {}

