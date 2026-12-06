package lk.doh.admin;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lk.doh.entity.RegistrationStatus;
import lk.doh.ticket.VerifiedTicketStatus;

/**
 * Authorized admin verification result shown before clicking "Confirm Check-in".
 */
public record AdminTicketScanVerifyResponse(
    UUID registrationId,
    UUID ticketId,
    String registrationReference,
    String ticketReference,
    String donorFullName,
    RegistrationStatus registrationStatus,
    VerifiedTicketStatus ticketStatus,
    String eventName,
    LocalDate eventDate,
    String venue,
    String timeZone,
    UUID assignedSlotId,
    String assignedSlotLabel,
    Instant assignedSlotStartTime,
    Instant assignedSlotEndTime,
    boolean eligibleForCheckIn,
    boolean alreadyCheckedIn,
    Instant checkedInAt,
    String checkedInByName,
    String checkedInByEmail,
    String checkInMethod,
    String ineligibleReason,
    String statusMessage
) {}
