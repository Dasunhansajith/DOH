package lk.doh.admin;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lk.doh.entity.CheckInMethod;

/**
 * Paginated audit history view of donor venue check-ins.
 */
public record AdminCheckInHistoryResponse(
    List<CheckInHistoryItem> items,
    int page,
    int size,
    long totalItems,
    int totalPages,
    long totalCheckedInCount,
    List<SlotFilterOption> slotOptions
) {

    public record CheckInHistoryItem(
        UUID checkInId,
        UUID registrationId,
        String registrationReference,
        String ticketReference,
        String donorName,
        UUID assignedSlotId,
        String assignedSlotLabel,
        Instant assignedSlotStartTime,
        Instant assignedSlotEndTime,
        Instant checkedInAt,
        String checkedInByEmail,
        String checkedInByName,
        CheckInMethod checkInMethod
    ) {}

    public record SlotFilterOption(UUID slotId, String slotLabel) {}
}
