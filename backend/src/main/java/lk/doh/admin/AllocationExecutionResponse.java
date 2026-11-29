package lk.doh.admin;

/**
 * Summary of an executed pending or waitlist batch allocation run.
 */
public record AllocationExecutionResponse(
    String mode,
    int processedCount,
    int assignedCount,
    int waitlistedCount,
    String message
) {}

