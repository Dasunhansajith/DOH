package lk.doh.ticket;

import java.time.LocalDate;
import lk.doh.dto.AssignedTimeSlotSummary;
import lk.doh.entity.RegistrationStatus;

/**
 * Privacy-preserving public verification response containing zero donor PII and zero raw tokens.
 */
public record TicketVerificationResponse(
    String ticketReference,
    VerifiedTicketStatus ticketStatus,
    RegistrationStatus registrationStatus,
    String eventName,
    LocalDate eventDate,
    String venue,
    AssignedTimeSlotSummary assignedTimeSlot,
    String message
) {}

