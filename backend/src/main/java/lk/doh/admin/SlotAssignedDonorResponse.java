package lk.doh.admin;

import java.time.Instant;
import java.util.UUID;
import lk.doh.entity.RegistrationStatus;

/**
 * Organizer summary of a donor assigned to a specific time slot.
 */
public record SlotAssignedDonorResponse(
    UUID registrationId,
    String registrationReference,
    String fullName,
    String email,
    String phone,
    RegistrationStatus registrationStatus,
    int appointmentVersion,
    boolean notificationConsent,
    Instant registeredAt
) {}

