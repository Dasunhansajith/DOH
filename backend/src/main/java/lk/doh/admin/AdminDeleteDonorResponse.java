package lk.doh.admin;

import java.time.Instant;
import java.util.UUID;
import lk.doh.entity.RegistrationStatus;

/**
 * Confirmation payload returned after an authenticated soft deletion of a donor registration.
 */
public record AdminDeleteDonorResponse(
    UUID registrationId,
    String registrationReference,
    String donorName,
    RegistrationStatus previousStatus,
    RegistrationStatus currentStatus,
    Instant deletedAt,
    String deletedByEmail,
    boolean ticketInvalidated,
    String invalidatedTicketReference,
    boolean slotSeatReleased,
    UUID releasedSlotId,
    String releasedSlotLabel,
    int cancelledNotificationsCount,
    UUID auditId,
    String message
) {}
