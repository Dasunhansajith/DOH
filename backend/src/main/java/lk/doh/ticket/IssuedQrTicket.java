package lk.doh.ticket;

import java.util.UUID;
import lk.doh.entity.TicketStatus;

/**
 * Safe, non-PII representation of a newly issued QR ticket returned to the registering donor.
 */
public record IssuedQrTicket(UUID ticketId, TicketStatus ticketStatus, String qrCodeDataUrl) {}

