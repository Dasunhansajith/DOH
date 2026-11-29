package lk.doh.admin;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Validated request body for manually reassigning a donor to a different donation time slot.
 */
public record ReassignDonorSlotRequest(
    @NotNull(message = "Destination time slot ID is required.") UUID newSlotId,
    @Size(max = 500, message = "Reassignment reason must not exceed 500 characters.") String reason
) {}

