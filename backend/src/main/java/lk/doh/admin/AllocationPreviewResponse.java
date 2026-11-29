package lk.doh.admin;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lk.doh.entity.RegistrationStatus;

/**
 * Dry-run preview for allocating existing PENDING_SLOT or WAITLISTED donors without mutating state.
 */
public record AllocationPreviewResponse(
    String mode,
    boolean scheduleConfirmed,
    int eligibleQueueCount,
    int projectedAssignedCount,
    int projectedWaitlistedCount,
    long totalAvailableSeatsBefore,
    List<SlotAllocationProjection> slotProjections,
    List<DonorAllocationPreviewItem> sampleDonors
) {

    public record SlotAllocationProjection(
        UUID slotId,
        String slotLabel,
        int capacity,
        int currentAllocated,
        int projectedAdditions,
        int projectedFinalAllocated
    ) {}

    public record DonorAllocationPreviewItem(
        UUID registrationId,
        String registrationReference,
        String donorName,
        Instant registeredAt,
        RegistrationStatus currentStatus,
        String projectedStatus,
        String projectedSlotLabel
    ) {}
}

