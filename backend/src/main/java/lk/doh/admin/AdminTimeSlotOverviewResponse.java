package lk.doh.admin;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import lk.doh.entity.EventScheduleStatus;

/**
 * Real-time overview of campaign schedule settings, registration counts, and chronological slots.
 */
public record AdminTimeSlotOverviewResponse(
    int editionYear,
    String eventName,
    LocalDate eventDate,
    String venue,
    String venueAddress,
    LocalTime startTime,
    LocalTime endTime,
    String timeZone,
    int slotDurationMinutes,
    int defaultSlotCapacity,
    EventScheduleStatus scheduleStatus,
    Instant scheduleConfirmedAt,
    boolean registrationOpen,
    long totalRegisteredDonors,
    long assignedDonors,
    long pendingDonors,
    long waitlistedDonors,
    long totalCapacity,
    long totalAllocated,
    long totalAvailableSeats,
    long previouslyNotifiedDonors,
    long donorsNeedingUpdatedNotification,
    List<TimeSlotView> slots
) {

    public record TimeSlotView(
        UUID slotId,
        String slotLabel,
        Instant startTime,
        Instant endTime,
        int capacity,
        int allocatedCount,
        int availableSeats,
        boolean active,
        String status
    ) {}
}

