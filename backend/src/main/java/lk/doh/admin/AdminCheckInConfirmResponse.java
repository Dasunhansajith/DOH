package lk.doh.admin;

import java.time.Instant;
import java.util.UUID;
import lk.doh.entity.CheckInMethod;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;

/**
 * Response returned when an authorized admin confirms a donor arrival check-in.
 */
public record AdminCheckInConfirmResponse(
    UUID checkInId,
    UUID registrationId,
    UUID ticketId,
    String registrationReference,
    String ticketReference,
    String donorFullName,
    RegistrationStatus registrationStatus,
    TicketStatus ticketStatus,
    UUID assignedSlotId,
    String assignedSlotLabel,
    Instant assignedSlotStartTime,
    Instant assignedSlotEndTime,
    Instant checkedInAt,
    String checkedInByName,
    String checkedInByEmail,
    CheckInMethod checkInMethod,
    String message
) {}
