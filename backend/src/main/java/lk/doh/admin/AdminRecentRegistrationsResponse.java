package lk.doh.admin;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lk.doh.entity.RegistrationStatus;

/**
 * Paginated summary of recent donor registrations omitting sensitive personal fields.
 */
public record AdminRecentRegistrationsResponse(
    List<RecentDonorItem> items,
    int page,
    int size,
    long totalItems,
    int totalPages
) {

    public record RecentDonorItem(
        UUID registrationId,
        String registrationReference,
        String donorName,
        Instant registeredAt,
        RegistrationStatus registrationStatus,
        String slotAssignmentStatus,
        String assignedSlotLabel,
        Instant assignedSlotStartTime,
        Instant assignedSlotEndTime,
        String checkInStatus,
        Instant checkedInAt
    ) {}
}

