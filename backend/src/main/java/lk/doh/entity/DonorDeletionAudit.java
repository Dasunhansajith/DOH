package lk.doh.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Immutable security audit record capturing donor deletion attempts and confirmed soft deletions.
 * Never persists admin passwords or sensitive donor secrets.
 */
@Entity
@Table(name = "donor_deletion_audits")
public class DonorDeletionAudit extends BaseAuditedEntity {

    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "donor_registration_id", nullable = false)
    private UUID donorRegistrationId;

    @Column(name = "registration_reference", length = 32)
    private String registrationReference;

    @Column(name = "admin_user_id")
    private UUID adminUserId;

    @Column(name = "admin_email", nullable = false, length = 254)
    private String adminEmail;

    @Column(name = "admin_name", length = 150)
    private String adminName;

    @Column(name = "action", nullable = false, length = 40)
    private String action;

    @Column(name = "outcome", nullable = false, length = 40)
    private String outcome;

    @Column(name = "previous_status", length = 30)
    private String previousStatus;

    @Column(name = "released_slot_id")
    private UUID releasedSlotId;

    @Column(name = "released_slot_label", length = 120)
    private String releasedSlotLabel;

    @Column(name = "invalidated_ticket_id")
    private UUID invalidatedTicketId;

    @Column(name = "cancelled_notifications_count", nullable = false)
    private int cancelledNotificationsCount = 0;

    @Column(name = "action_at", nullable = false)
    private Instant actionAt;

    @Column(name = "detail_note", length = 500)
    private String detailNote;

    public UUID getEventId() {
        return eventId;
    }

    public void setEventId(UUID eventId) {
        this.eventId = eventId;
    }

    public UUID getDonorRegistrationId() {
        return donorRegistrationId;
    }

    public void setDonorRegistrationId(UUID donorRegistrationId) {
        this.donorRegistrationId = donorRegistrationId;
    }

    public String getRegistrationReference() {
        return registrationReference;
    }

    public void setRegistrationReference(String registrationReference) {
        this.registrationReference = registrationReference;
    }

    public UUID getAdminUserId() {
        return adminUserId;
    }

    public void setAdminUserId(UUID adminUserId) {
        this.adminUserId = adminUserId;
    }

    public String getAdminEmail() {
        return adminEmail;
    }

    public void setAdminEmail(String adminEmail) {
        this.adminEmail = adminEmail;
    }

    public String getAdminName() {
        return adminName;
    }

    public void setAdminName(String adminName) {
        this.adminName = adminName;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        this.outcome = outcome;
    }

    public String getPreviousStatus() {
        return previousStatus;
    }

    public void setPreviousStatus(String previousStatus) {
        this.previousStatus = previousStatus;
    }

    public UUID getReleasedSlotId() {
        return releasedSlotId;
    }

    public void setReleasedSlotId(UUID releasedSlotId) {
        this.releasedSlotId = releasedSlotId;
    }

    public String getReleasedSlotLabel() {
        return releasedSlotLabel;
    }

    public void setReleasedSlotLabel(String releasedSlotLabel) {
        this.releasedSlotLabel = releasedSlotLabel;
    }

    public UUID getInvalidatedTicketId() {
        return invalidatedTicketId;
    }

    public void setInvalidatedTicketId(UUID invalidatedTicketId) {
        this.invalidatedTicketId = invalidatedTicketId;
    }

    public int getCancelledNotificationsCount() {
        return cancelledNotificationsCount;
    }

    public void setCancelledNotificationsCount(int cancelledNotificationsCount) {
        this.cancelledNotificationsCount = cancelledNotificationsCount;
    }

    public Instant getActionAt() {
        return actionAt;
    }

    public void setActionAt(Instant actionAt) {
        this.actionAt = actionAt;
    }

    public String getDetailNote() {
        return detailNote;
    }

    public void setDetailNote(String detailNote) {
        this.detailNote = detailNote;
    }
}
