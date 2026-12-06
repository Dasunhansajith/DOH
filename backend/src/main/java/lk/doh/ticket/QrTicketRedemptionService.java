package lk.doh.ticket;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Locale;
import lk.doh.config.NotificationProperties;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.QrTicket;
import lk.doh.entity.QrTicketRedemptionToken;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates and validates expiring one-time QR ticket redemption links for outbound emails.
 * Never persists plaintext redemption tokens or plaintext QR verification tokens.
 */
@Service
public class QrTicketRedemptionService {

    private static final Logger log = LoggerFactory.getLogger(QrTicketRedemptionService.class);
    private static final String GENERIC_FAILURE_MESSAGE =
        "This QR ticket link could not be verified. Please check your registered email or request a new pass email.";
    private static final String EXPIRED_OR_USED_MESSAGE =
        "This one-time QR ticket link has expired, been locked, or has already been redeemed.";

    private final QrTicketRepository qrTicketRepository;
    private final QrTicketRedemptionTokenRepository redemptionTokenRepository;
    private final QrTicketTokenService tokenService;
    private final QrCodeRenderer qrCodeRenderer;
    private final TicketVerificationService ticketVerificationService;
    private final NotificationProperties notificationProperties;

    public QrTicketRedemptionService(
        QrTicketRepository qrTicketRepository,
        QrTicketRedemptionTokenRepository redemptionTokenRepository,
        QrTicketTokenService tokenService,
        QrCodeRenderer qrCodeRenderer,
        TicketVerificationService ticketVerificationService,
        NotificationProperties notificationProperties
    ) {
        this.qrTicketRepository = qrTicketRepository;
        this.redemptionTokenRepository = redemptionTokenRepository;
        this.tokenService = tokenService;
        this.qrCodeRenderer = qrCodeRenderer;
        this.ticketVerificationService = ticketVerificationService;
        this.notificationProperties = notificationProperties;
    }

    /**
     * Creates a fresh expiring one-time redemption link for an email dispatch attempt.
     * Any earlier unredeemed link for the same notification job is revoked automatically.
     * Returns {@code null} when the donor has no active non-revoked QR ticket.
     */
    @Transactional
    public String issueRedemptionLinkForEmail(NotificationJob job) {
        QrTicket ticket = qrTicketRepository
            .findByDonorRegistrationId(job.getDonorRegistration().getId())
            .orElse(null);
        if (
            ticket == null
                || ticket.getStatus() == TicketStatus.REVOKED
                || job.getDonorRegistration().isDeleted()
                || job.getDonorRegistration().getStatus() == RegistrationStatus.CANCELLED
        ) {
            return null;
        }

        Instant now = Instant.now();
        redemptionTokenRepository.revokeUnredeemedByNotificationJobId(job.getId(), now);

        String rawRedemptionCode = tokenService.generateRawToken();
        String redemptionHash = tokenService.hashToken(rawRedemptionCode);

        QrTicketRedemptionToken record = new QrTicketRedemptionToken();
        record.setQrTicket(ticket);
        record.setNotificationJob(job);
        record.setRedemptionTokenHash(redemptionHash);
        record.setExpiresAt(now.plusSeconds(notificationProperties.getRedemptionLinkTtlSeconds()));
        redemptionTokenRepository.saveAndFlush(record);

        return tokenService.buildRedemptionUrl(rawRedemptionCode);
    }

    /**
     * Validates a one-time email redemption link + registered email address and mints a fresh QR code
     * compatible with {@code POST /api/tickets/verify}.
     */
    @Transactional(noRollbackFor = InvalidTicketRedemptionException.class)
    public TicketRedemptionResponse redeemTicket(String rawCode, String rawEmail) {
        if (!tokenService.isWellFormedToken(rawCode) || rawEmail == null || rawEmail.isBlank()) {
            throw new InvalidTicketRedemptionException(HttpStatus.BAD_REQUEST, GENERIC_FAILURE_MESSAGE);
        }

        String normalizedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
        String codeHash = tokenService.hashToken(rawCode.trim());
        Instant now = Instant.now();

        QrTicketRedemptionToken record = redemptionTokenRepository
            .findDetailedByRedemptionTokenHash(codeHash)
            .orElseThrow(
                () ->
                    new InvalidTicketRedemptionException(
                        HttpStatus.NOT_FOUND,
                        GENERIC_FAILURE_MESSAGE
                    )
            );

        if (record.getRedeemedAt() != null || record.isRevoked() || !record.getExpiresAt().isAfter(now)) {
            throw new InvalidTicketRedemptionException(HttpStatus.GONE, EXPIRED_OR_USED_MESSAGE);
        }

        String expectedEmail =
            record.getQrTicket().getDonorRegistration().getEmail().trim().toLowerCase(Locale.ROOT);
        boolean emailMatches = MessageDigest.isEqual(
            normalizedEmail.getBytes(StandardCharsets.UTF_8),
            expectedEmail.getBytes(StandardCharsets.UTF_8)
        );
        if (!emailMatches) {
            redemptionTokenRepository.incrementFailedAttempts(
                record.getId(),
                notificationProperties.getMaxRedemptionFailedAttempts(),
                now
            );
            throw new InvalidTicketRedemptionException(
                HttpStatus.NOT_FOUND,
                GENERIC_FAILURE_MESSAGE
            );
        }

        QrTicket ticket = record.getQrTicket();
        if (
            ticket.getStatus() == TicketStatus.REVOKED
                || ticket.getDonorRegistration().isDeleted()
                || ticket.getDonorRegistration().getStatus() == RegistrationStatus.CANCELLED
        ) {
            throw new InvalidTicketRedemptionException(HttpStatus.GONE, EXPIRED_OR_USED_MESSAGE);
        }
        TicketVerificationResponse summary = ticketVerificationService.toVerificationResponse(ticket);

        String qrCodeDataUrl = null;
        String newQrTokenHash = null;
        if (summary.ticketStatus() == VerifiedTicketStatus.VALID) {
            String rawQrToken = tokenService.generateRawToken();
            newQrTokenHash = tokenService.hashToken(rawQrToken);
            String verifyUrl = tokenService.buildVerificationUrl(rawQrToken);
            qrCodeDataUrl = qrCodeRenderer.renderPngDataUrl(verifyUrl);
        }

        int updated = redemptionTokenRepository.markRedeemedAtomically(
            record.getId(),
            newQrTokenHash,
            now
        );
        if (updated != 1) {
            throw new InvalidTicketRedemptionException(HttpStatus.GONE, EXPIRED_OR_USED_MESSAGE);
        }

        log.info(
            "Redeemed one-time QR link redemptionId={} ticketId={} status={}",
            record.getId(),
            ticket.getId(),
            summary.ticketStatus()
        );

        return new TicketRedemptionResponse(
            summary.ticketReference(),
            summary.ticketStatus(),
            summary.registrationStatus(),
            summary.eventName(),
            summary.eventDate(),
            summary.venue(),
            summary.assignedTimeSlot(),
            qrCodeDataUrl,
            summary.message()
        );
    }
}
