package lk.doh.ticket;

import java.time.Instant;
import java.util.Locale;
import lk.doh.dto.AssignedTimeSlotSummary;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.QrTicket;
import lk.doh.entity.QrTicketRedemptionToken;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Strictly read-only QR ticket verification service.
 * Never mutates ticket or registration records and never exposes donor PII or raw tokens.
 */
@Service
public class TicketVerificationService {

    private static final Logger log = LoggerFactory.getLogger(TicketVerificationService.class);

    private final QrTicketRepository qrTicketRepository;
    private final QrTicketRedemptionTokenRepository redemptionTokenRepository;
    private final QrTicketTokenService tokenService;

    public TicketVerificationService(
        QrTicketRepository qrTicketRepository,
        QrTicketRedemptionTokenRepository redemptionTokenRepository,
        QrTicketTokenService tokenService
    ) {
        this.qrTicketRepository = qrTicketRepository;
        this.redemptionTokenRepository = redemptionTokenRepository;
        this.tokenService = tokenService;
    }

    /**
     * Validates a QR ticket token by format check and SHA-256 hash lookup without exposing donor PII.
     */
    @Transactional(readOnly = true)
    public TicketVerificationResponse verifyToken(String rawToken) {
        if (rawToken == null || !tokenService.isWellFormedToken(rawToken)) {
            throw new InvalidTicketTokenException(HttpStatus.BAD_REQUEST);
        }

        String tokenHash = tokenService.hashToken(rawToken.trim());
        QrTicket ticket = qrTicketRepository
            .findDetailedByTokenHash(tokenHash)
            .or(
                () ->
                    redemptionTokenRepository
                        .findDetailedByQrTokenHash(tokenHash)
                        .map(QrTicketRedemptionToken::getQrTicket)
            )
            .orElseThrow(() -> new InvalidTicketTokenException(HttpStatus.NOT_FOUND));

        TicketVerificationResponse response = toVerificationResponse(ticket);
        log.info(
            "Verified QR ticket id={} status={} registrationStatus={}",
            ticket.getId(),
            response.ticketStatus(),
            response.registrationStatus()
        );
        return response;
    }

    public TicketVerificationResponse toVerificationResponse(QrTicket ticket) {
        DonorRegistration registration = ticket.getDonorRegistration();
        EventConfig event = registration.getEvent();
        TimeSlot timeSlot = registration.getTimeSlot();

        VerifiedTicketStatus resolvedStatus = resolveTicketStatus(ticket, registration);
        String message = resolveMessage(resolvedStatus, registration.getStatus());

        AssignedTimeSlotSummary slotSummary =
            (resolvedStatus == VerifiedTicketStatus.CANCELLED || timeSlot == null)
                ? null
                : new AssignedTimeSlotSummary(
                    timeSlot.getId(),
                    timeSlot.getSlotLabel(),
                    timeSlot.getStartTime(),
                    timeSlot.getEndTime()
                );

        return new TicketVerificationResponse(
            formatTicketReference(ticket),
            resolvedStatus,
            registration.getStatus(),
            event.getEventName(),
            event.getEventDate(),
            event.getVenue(),
            event.getVenueAddress(),
            event.getTimeZone(),
            slotSummary,
            message
        );
    }

    private VerifiedTicketStatus resolveTicketStatus(QrTicket ticket, DonorRegistration registration) {
        if (
            ticket.getStatus() == TicketStatus.REVOKED
                || registration.getStatus() == RegistrationStatus.CANCELLED
                || registration.isDeleted()
        ) {
            return VerifiedTicketStatus.CANCELLED;
        }
        if (
            ticket.getStatus() == TicketStatus.EXPIRED
                || (ticket.getExpiresAt() != null && !ticket.getExpiresAt().isAfter(Instant.now()))
        ) {
            return VerifiedTicketStatus.EXPIRED;
        }
        if (
            ticket.getStatus() == TicketStatus.CHECKED_IN
                || registration.getStatus() == RegistrationStatus.CHECKED_IN
        ) {
            return VerifiedTicketStatus.CHECKED_IN;
        }
        return VerifiedTicketStatus.VALID;
    }

    private String resolveMessage(
        VerifiedTicketStatus ticketStatus,
        RegistrationStatus registrationStatus
    ) {
        return switch (ticketStatus) {
            case CANCELLED ->
                registrationStatus == RegistrationStatus.DELETED
                    ? "This donor registration has been deleted and the pass is no longer valid for check-in."
                    : "This donor pass has been cancelled and is no longer valid for check-in.";
            case EXPIRED ->
                "This donor pass has expired and can no longer be used for check-in.";
            case CHECKED_IN ->
                "This donor pass has already been checked in at the campaign.";
            case VALID ->
                switch (registrationStatus) {
                    case PENDING_SLOT ->
                        "Your registration is recorded. Your donation time slot will be assigned later.";
                    case WAITLISTED ->
                        "Your registration is recorded on the waitlist. Organizers will notify you if a slot becomes available.";
                    default ->
                        "Your donor pass is verified and ready for your scheduled donation window.";
                };
        };
    }

    private String formatTicketReference(QrTicket ticket) {
        String compactId = ticket.getId().toString().replace("-", "").toUpperCase(Locale.ROOT);
        return "DOH-" + compactId.substring(0, 8);
    }
}
