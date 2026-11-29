package lk.doh.dto;

import java.time.LocalDate;
import java.util.UUID;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;

/**
 * Minimal, privacy-preserving registration response (never exposes PII or internal DB entities).
 */
public record DonorRegistrationResponse(
    UUID registrationId,
    RegistrationStatus registrationStatus,
    AssignedTimeSlotSummary assignedTimeSlot,
    String confirmationMessage,
    UUID ticketId,
    TicketStatus ticketStatus,
    String qrCodeDataUrl,
    LocalDate eventDate,
    String venue,
    String venueAddress,
    String eventTimeZone
) {}

