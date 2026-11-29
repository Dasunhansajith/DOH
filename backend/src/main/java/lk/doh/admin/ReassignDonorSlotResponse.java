package lk.doh.admin;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Confirmation payload returned after a transactional manual donor slot reassignment.
 */
public record ReassignDonorSlotResponse(
    UUID registrationId,
    String registrationReference,
    String fullName,
    LocalDate eventDate,
    UUID previousSlotId,
    String previousSlotLabel,
    UUID newSlotId,
    String newSlotLabel,
    Instant newSlotStartTime,
    Instant newSlotEndTime,
    int appointmentVersion,
    boolean previouslyNotified,
    String reason,
    Instant reassignedAt
) {}

