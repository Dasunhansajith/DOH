package lk.doh.admin;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import lk.doh.entity.CheckInMethod;

/**
 * Real-time campaign overview metrics, slot check-in breakdown, and recent check-ins for the
 * admin dashboard.
 */
public record AdminDashboardOverviewResponse(
    int editionYear,
    String eventName,
    LocalDate eventDate,
    LocalTime startTime,
    LocalTime endTime,
    String venue,
    boolean registrationOpen,
    boolean autoSlotAllocationEnabled,
    String notes,
    long totalRegisteredDonors,
    long checkedInDonors,
    long awaitingCheckInDonors,
    long pendingSlotDonors,
    long confirmedDonors,
    long waitlistedDonors,
    long cancelledDonors,
    boolean checkInDataAvailable,
    long activeTimeSlotCount,
    long totalSlotCapacity,
    long totalSlotAllocated,
    List<SlotCheckInBreakdownItem> slotCheckInBreakdown,
    List<RecentCheckInItem> recentCheckIns
) {

    public record SlotCheckInBreakdownItem(
        UUID slotId,
        String slotLabel,
        Instant startTime,
        Instant endTime,
        int capacity,
        int assignedCount,
        long checkedInCount
    ) {}

    public record RecentCheckInItem(
        UUID checkInId,
        String registrationReference,
        String ticketReference,
        String donorName,
        String slotLabel,
        Instant checkedInAt,
        String checkedInByName,
        String checkedInByEmail,
        CheckInMethod checkInMethod
    ) {}
}
