package lk.doh.admin;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Real-time campaign overview metrics and event configuration summary for the admin dashboard.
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
    long totalSlotAllocated
) {}

