package lk.doh.admin;

import java.time.Instant;
import java.util.UUID;
import lk.doh.config.RegistrationProperties;
import lk.doh.entity.AdminUser;
import lk.doh.entity.DonorDeletionAudit;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.QrTicket;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.exception.EventNotConfiguredException;
import lk.doh.repository.AdminUserRepository;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.security.AdminPrincipal;
import lk.doh.security.AdminRoleSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Executes step-up password-verified, concurrency-safe soft deletions of donor registrations:
 * validates only the currently authenticated admin's BCrypt password hash under lockout rate
 * limiting, releases any allocated time slot seat once, revokes the QR ticket and one-time
 * redemption tokens, cancels pending/queued notifications, preserves audit history, and never logs
 * secrets or donor PII.
 */
@Service
public class AdminDonorDeletionService {

    private static final Logger log = LoggerFactory.getLogger(AdminDonorDeletionService.class);

    private final EventConfigRepository eventConfigRepository;
    private final DonorRegistrationRepository donorRegistrationRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final QrTicketRepository qrTicketRepository;
    private final QrTicketRedemptionTokenRepository redemptionTokenRepository;
    private final NotificationJobRepository notificationJobRepository;
    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminDeleteRateLimiter deleteRateLimiter;
    private final DonorDeletionAuditHelper auditHelper;
    private final RegistrationProperties registrationProperties;

    public AdminDonorDeletionService(
        EventConfigRepository eventConfigRepository,
        DonorRegistrationRepository donorRegistrationRepository,
        TimeSlotRepository timeSlotRepository,
        QrTicketRepository qrTicketRepository,
        QrTicketRedemptionTokenRepository redemptionTokenRepository,
        NotificationJobRepository notificationJobRepository,
        AdminUserRepository adminUserRepository,
        PasswordEncoder passwordEncoder,
        AdminDeleteRateLimiter deleteRateLimiter,
        DonorDeletionAuditHelper auditHelper,
        RegistrationProperties registrationProperties
    ) {
        this.eventConfigRepository = eventConfigRepository;
        this.donorRegistrationRepository = donorRegistrationRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.qrTicketRepository = qrTicketRepository;
        this.redemptionTokenRepository = redemptionTokenRepository;
        this.notificationJobRepository = notificationJobRepository;
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.deleteRateLimiter = deleteRateLimiter;
        this.auditHelper = auditHelper;
        this.registrationProperties = registrationProperties;
    }

    @Transactional(
        noRollbackFor = {AdminDonorDeletionException.class, DonorNotFoundException.class}
    )
    public AdminDeleteDonorResponse deleteDonorRegistration(
        UUID registrationId,
        AdminDeleteDonorRequest request
    ) {
        AdminUser admin = requireAuthenticatedActiveAdmin();
        EventConfig event = requireActiveEvent();

        if (!Boolean.TRUE.equals(request.acknowledged())) {
            throw new AdminDonorDeletionException(
                HttpStatus.BAD_REQUEST,
                "ACKNOWLEDGEMENT_REQUIRED",
                "You must acknowledge that deletion invalidates the QR ticket and removes the registration."
            );
        }

        long lockoutRemaining = deleteRateLimiter.checkLockoutRemainingSeconds(admin.getId());
        if (lockoutRemaining > 0L) {
            auditHelper.recordRejectedAttempt(
                event.getId(),
                registrationId,
                null,
                admin,
                "SOFT_DELETE",
                "REJECTED_RATE_LIMITED",
                null,
                "Deletion blocked during temporary lockout after repeated invalid password attempts."
            );
            log.warn(
                "Blocked donor deletion during password verification lockout adminId={} registrationId={}",
                admin.getId(),
                registrationId
            );
            throw new AdminDonorDeletionException(
                HttpStatus.TOO_MANY_REQUESTS,
                "DELETE_RATE_LIMITED",
                "Too many failed password verification attempts. Please wait "
                    + lockoutRemaining
                    + " seconds and try again.",
                lockoutRemaining
            );
        }

        // Always verify against the currently authenticated admin's own BCrypt hash BEFORE reading/exposing target state.
        if (!passwordEncoder.matches(request.password(), admin.getPasswordHash())) {
            deleteRateLimiter.recordFailedPasswordAttempt(admin.getId());
            auditHelper.recordRejectedAttempt(
                event.getId(),
                registrationId,
                null,
                admin,
                "SOFT_DELETE",
                "REJECTED_INVALID_PASSWORD",
                null,
                "Rejected donor deletion because admin password confirmation failed."
            );
            log.warn(
                "Rejected donor deletion due to invalid password verification adminId={} registrationId={}",
                admin.getId(),
                registrationId
            );
            throw new AdminDonorDeletionException(
                HttpStatus.FORBIDDEN,
                "PASSWORD_VERIFICATION_FAILED",
                "Password verification failed. The donor registration was not deleted."
            );
        }

        deleteRateLimiter.clearFailures(admin.getId());

        // Acquire row lock on donor registration first (lock hierarchy: DonorRegistration -> TimeSlot -> QrTicket).
        DonorRegistration donor = donorRegistrationRepository
            .findByIdForUpdate(registrationId)
            .filter(found -> found.getEvent().getId().equals(event.getId()))
            .orElse(null);

        if (donor == null) {
            auditHelper.recordRejectedAttempt(
                event.getId(),
                registrationId,
                null,
                admin,
                "SOFT_DELETE",
                "REJECTED_NOT_FOUND",
                null,
                "Requested donor registration does not exist for this campaign."
            );
            throw new DonorNotFoundException("Donor registration was not found for this campaign.");
        }

        String regRef = AdminDonorViewMapper.toRegistrationReference(donor.getId());
        if (donor.isDeleted()) {
            auditHelper.recordRejectedAttempt(
                event.getId(),
                donor.getId(),
                regRef,
                admin,
                "SOFT_DELETE",
                "REJECTED_ALREADY_DELETED",
                donor.getStatus().name(),
                "Rejected repeated deletion because registration was already deleted."
            );
            throw new AdminDonorDeletionException(
                HttpStatus.CONFLICT,
                "ALREADY_DELETED",
                "This donor registration has already been deleted."
            );
        }

        Instant now = Instant.now();
        RegistrationStatus previousStatus = donor.getStatus();
        String donorName = donor.getFullName();

        // 1. Release allocated time slot seat safely and at most once.
        UUID releasedSlotId = null;
        String releasedSlotLabel = null;
        boolean slotSeatReleased = false;
        TimeSlot currentSlot = donor.getTimeSlot();
        if (currentSlot != null) {
            UUID slotId = currentSlot.getId();
            TimeSlot lockedSlot = timeSlotRepository.findByIdForUpdate(slotId).orElse(null);
            if (lockedSlot != null) {
                releasedSlotId = lockedSlot.getId();
                releasedSlotLabel = lockedSlot.getSlotLabel();
                if (lockedSlot.getAllocatedCount() > 0) {
                    lockedSlot.setAllocatedCount(lockedSlot.getAllocatedCount() - 1);
                    timeSlotRepository.saveAndFlush(lockedSlot);
                    slotSeatReleased = true;
                }
            }
            donor.setTimeSlot(null);
        }

        // 2. Revoke associated QR ticket and all unredeemed one-time email redemption tokens.
        boolean ticketInvalidated = false;
        UUID invalidatedTicketId = null;
        String invalidatedTicketRef = null;
        QrTicket ticket = qrTicketRepository
            .findByDonorRegistrationIdForUpdate(donor.getId())
            .orElse(null);
        if (ticket != null) {
            invalidatedTicketId = ticket.getId();
            invalidatedTicketRef = AdminDonorViewMapper.toTicketReference(ticket.getId());
            if (ticket.getStatus() != TicketStatus.REVOKED) {
                ticket.setStatus(TicketStatus.REVOKED);
                qrTicketRepository.saveAndFlush(ticket);
            }
            redemptionTokenRepository.revokeAllUnredeemedByTicketId(ticket.getId(), now);
            ticketInvalidated = true;
        }

        // 3. Cancel any queued/pending outbound Email or SMS notifications for this donor.
        int cancelledNotifications = notificationJobRepository.cancelAllPendingJobsForDeletedDonor(
            donor.getId(),
            "Cancelled because donor registration was deleted by administrator.",
            now
        );

        // 4. Transition registration to soft-deleted state (preserving record + historical check-in audit if any).
        donor.setStatus(RegistrationStatus.DELETED);
        donor.setDeletedAt(now);
        donor.setDeletedByAdminId(admin.getId());
        donor.setDeletedByEmail(admin.getEmail());
        donorRegistrationRepository.saveAndFlush(donor);

        // 5. Persist immutable deletion audit record atomically.
        DonorDeletionAudit savedAudit = auditHelper.recordSuccessfulDeletion(
            event.getId(),
            donor.getId(),
            regRef,
            admin,
            previousStatus.name(),
            releasedSlotId,
            releasedSlotLabel,
            invalidatedTicketId,
            cancelledNotifications,
            now,
            buildAuditNote(slotSeatReleased, releasedSlotLabel, ticketInvalidated, cancelledNotifications)
        );

        log.info(
            "Soft-deleted donor registration id={} ref={} adminId={} auditId={} slotReleased={} cancelledJobs={}",
            donor.getId(),
            regRef,
            admin.getId(),
            savedAudit.getId(),
            slotSeatReleased,
            cancelledNotifications
        );

        return new AdminDeleteDonorResponse(
            donor.getId(),
            regRef,
            donorName,
            previousStatus,
            RegistrationStatus.DELETED,
            now,
            admin.getEmail(),
            ticketInvalidated,
            invalidatedTicketRef,
            slotSeatReleased,
            releasedSlotId,
            releasedSlotLabel,
            cancelledNotifications,
            savedAudit.getId(),
            buildResponseMessage(regRef, slotSeatReleased, releasedSlotLabel, ticketInvalidated)
        );
    }

    private AdminUser requireAuthenticatedActiveAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new AdminAuthenticationFailedException();
        }

        AdminUser admin = null;
        if (auth.getPrincipal() instanceof AdminPrincipal principal && principal.getAdminId() != null) {
            admin = adminUserRepository.findById(principal.getAdminId()).orElse(null);
        } else if (auth.getName() != null && !auth.getName().isBlank()) {
            admin = adminUserRepository.findByEmailIgnoreCase(auth.getName()).orElse(null);
        }

        if (admin == null || !admin.isActive() || !AdminRoleSupport.isLeadAdmin(admin.getRole())) {
            throw new AdminAuthenticationFailedException();
        }
        return admin;
    }

    private EventConfig requireActiveEvent() {
        int editionYear = registrationProperties.getEditionYear();
        return eventConfigRepository
            .findByEditionYear(editionYear)
            .orElseThrow(
                () ->
                    new EventNotConfiguredException(
                        "Campaign edition " + editionYear + " is not configured."
                    )
            );
    }

    private String buildAuditNote(
        boolean slotSeatReleased,
        String releasedSlotLabel,
        boolean ticketInvalidated,
        int cancelledNotifications
    ) {
        return "Soft-deleted donor registration ("
            + (ticketInvalidated ? "QR ticket revoked" : "no QR ticket")
            + (slotSeatReleased
                ? ", released slot seat [" + (releasedSlotLabel != null ? releasedSlotLabel : "assigned") + "]"
                : ", no slot seat held")
            + ", cancelled "
            + cancelledNotifications
            + " pending notification(s)).";
    }

    private String buildResponseMessage(
        String regRef,
        boolean slotSeatReleased,
        String releasedSlotLabel,
        boolean ticketInvalidated
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Registration ").append(regRef).append(" has been deleted.");
        if (ticketInvalidated) {
            sb.append(" QR ticket invalidated.");
        }
        if (slotSeatReleased) {
            sb.append(" Released 1 seat in ")
                .append(releasedSlotLabel != null ? releasedSlotLabel : "assigned slot")
                .append(".");
        }
        return sb.toString();
    }
}
