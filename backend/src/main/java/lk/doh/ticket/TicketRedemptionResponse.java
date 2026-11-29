package lk.doh.ticket;

import java.time.LocalDate;
import lk.doh.dto.AssignedTimeSlotSummary;
import lk.doh.entity.RegistrationStatus;

/**
 * Safe response returned upon redeeming an expiring one-time email QR ticket link.
 * Never exposes donor PII or plaintext persistence secrets.
 */
public record TicketRedemptionResponse(
    String ticketReference,
    VerifiedTicketStatus ticketStatus,
    RegistrationStatus registrationStatus,
    String eventName,
    LocalDate eventDate,
    String venue,
    AssignedTimeSlotSummary assignedTimeSlot,
    String qrCodeDataUrl,
    String message
) {}

