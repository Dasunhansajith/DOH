package lk.doh.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Minimal assigned slot window metadata returned to the donor upon confirmed allocation.
 */
public record AssignedTimeSlotSummary(
    UUID slotId,
    String slotLabel,
    Instant startTime,
    Instant endTime
) {}

