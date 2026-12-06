package lk.doh.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Privacy-preserving public campaign details consumed by Homepage, Event Details, and Registration
 * pages. Never exposes donor PII or provider secrets.
 */
public record PublicEventResponse(
    int editionYear,
    String eventName,
    LocalDate eventDate,
    LocalTime startTime,
    LocalTime endTime,
    String venue,
    String venueAddress,
    String timeZone,
    String scheduleStatus,
    String publicContactEmail,
    String publicContactPhone,
    String notes,
    boolean registrationOpen,
    Instant registrationDeadline,
    boolean registrationCurrentlyOpen,
    String registrationClosedReason,
    String registrationAnnouncement,
    boolean autoSlotAllocationEnabled,
    long activeSlotCount,
    long remainingSlotCapacity,
    String countdownTargetIso
) {}
