package lk.doh.admin;

import java.time.Instant;
import java.util.UUID;
import lk.doh.entity.AdminUser;
import lk.doh.entity.DonorDeletionAudit;
import lk.doh.repository.DonorDeletionAuditRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists immutable donor deletion audit entries. Rejected attempts commit in {@code REQUIRES_NEW}
 * transactions so security events are preserved even when the endpoint returns 4xx/429.
 * Never persists passwords or secret tokens.
 */
@Service
public class DonorDeletionAuditHelper {

    private final DonorDeletionAuditRepository auditRepository;

    public DonorDeletionAuditHelper(DonorDeletionAuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public DonorDeletionAudit recordRejectedAttempt(
        UUID eventId,
        UUID donorRegistrationId,
        String registrationReference,
        AdminUser admin,
        String action,
        String outcome,
        String previousStatus,
        String detailNote
    ) {
        DonorDeletionAudit audit = buildBaseAudit(
            eventId,
            donorRegistrationId,
            registrationReference,
            admin,
            action,
            outcome,
            previousStatus,
            Instant.now(),
            detailNote
        );
        return auditRepository.saveAndFlush(audit);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public DonorDeletionAudit recordSuccessfulDeletion(
        UUID eventId,
        UUID donorRegistrationId,
        String registrationReference,
        AdminUser admin,
        String previousStatus,
        UUID releasedSlotId,
        String releasedSlotLabel,
        UUID invalidatedTicketId,
        int cancelledNotificationsCount,
        Instant deletedAt,
        String detailNote
    ) {
        DonorDeletionAudit audit = buildBaseAudit(
            eventId,
            donorRegistrationId,
            registrationReference,
            admin,
            "SOFT_DELETE",
            "SUCCEEDED",
            previousStatus,
            deletedAt,
            detailNote
        );
        audit.setReleasedSlotId(releasedSlotId);
        audit.setReleasedSlotLabel(releasedSlotLabel);
        audit.setInvalidatedTicketId(invalidatedTicketId);
        audit.setCancelledNotificationsCount(cancelledNotificationsCount);
        return auditRepository.saveAndFlush(audit);
    }

    private DonorDeletionAudit buildBaseAudit(
        UUID eventId,
        UUID donorRegistrationId,
        String registrationReference,
        AdminUser admin,
        String action,
        String outcome,
        String previousStatus,
        Instant actionAt,
        String detailNote
    ) {
        DonorDeletionAudit audit = new DonorDeletionAudit();
        audit.setEventId(eventId);
        audit.setDonorRegistrationId(donorRegistrationId);
        audit.setRegistrationReference(registrationReference);
        audit.setAdminUserId(admin.getId());
        audit.setAdminEmail(admin.getEmail());
        audit.setAdminName(admin.getFullName());
        audit.setAction(action);
        audit.setOutcome(outcome);
        audit.setPreviousStatus(previousStatus);
        audit.setActionAt(actionAt);
        audit.setDetailNote(truncate(detailNote, 500));
        return audit;
    }

    private String truncate(String value, int maxLen) {
        if (value == null) return null;
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
