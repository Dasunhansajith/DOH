package lk.doh.ticket;

import java.time.Instant;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.QrTicket;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;
import lk.doh.repository.QrTicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Issues unique hashed QR tickets inside the active donor registration transaction.
 */
@Service
public class QrTicketIssuanceService {

    private static final Logger log = LoggerFactory.getLogger(QrTicketIssuanceService.class);

    private final QrTicketRepository qrTicketRepository;
    private final QrTicketTokenService tokenService;
    private final QrCodeRenderer qrCodeRenderer;

    public QrTicketIssuanceService(
        QrTicketRepository qrTicketRepository,
        QrTicketTokenService tokenService,
        QrCodeRenderer qrCodeRenderer
    ) {
        this.qrTicketRepository = qrTicketRepository;
        this.tokenService = tokenService;
        this.qrCodeRenderer = qrCodeRenderer;
    }

    /**
     * Generates and persists a single QR ticket for a saved donor registration.
     * Must execute inside an active transaction so failures roll back registration and slot state.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public IssuedQrTicket issueTicketForRegistration(DonorRegistration registration) {
        if (registration == null || registration.getId() == null) {
            throw new IllegalArgumentException(
                "Persisted donor registration is required before issuing a QR ticket."
            );
        }
        if (registration.getStatus() == RegistrationStatus.CANCELLED) {
            throw new QrTicketGenerationException(
                "Cannot issue a QR ticket for a cancelled registration."
            );
        }

        if (qrTicketRepository.findByDonorRegistrationId(registration.getId()).isPresent()) {
            throw new QrTicketGenerationException(
                "A QR ticket has already been issued for this registration."
            );
        }

        String rawToken = tokenService.generateRawToken();
        String tokenHash = tokenService.hashToken(rawToken);
        String verificationUrl = tokenService.buildVerificationUrl(rawToken);

        QrTicket ticket = new QrTicket();
        ticket.setDonorRegistration(registration);
        ticket.setTokenHash(tokenHash);
        ticket.setStatus(TicketStatus.ISSUED);
        ticket.setIssuedAt(Instant.now());

        QrTicket savedTicket;
        try {
            savedTicket = qrTicketRepository.saveAndFlush(ticket);
        } catch (DataIntegrityViolationException ex) {
            throw new QrTicketGenerationException(
                "Unable to persist a unique QR ticket for registration.",
                ex
            );
        }

        String qrCodeDataUrl = qrCodeRenderer.renderPngDataUrl(verificationUrl);

        log.info(
            "Issued QR ticket id={} registrationId={} status={}",
            savedTicket.getId(),
            registration.getId(),
            savedTicket.getStatus()
        );

        return new IssuedQrTicket(savedTicket.getId(), savedTicket.getStatus(), qrCodeDataUrl);
    }
}
