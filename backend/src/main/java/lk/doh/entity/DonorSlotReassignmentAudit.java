package lk.doh.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Append-only audit entry recording manual admin donor time slot reassignments.
 */
@Entity
@Table(name = "donor_slot_reassignment_audits")
public class DonorSlotReassignmentAudit extends BaseAuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private EventConfig event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "donor_registration_id", nullable = false)
    private DonorRegistration donorRegistration;

    @Column(name = "registration_reference", nullable = false, length = 32)
    private String registrationReference;

    @Column(name = "previous_slot_id")
    private UUID previousSlotId;

    @Column(name = "previous_slot_label", length = 120)
    private String previousSlotLabel;

    @Column(name = "new_slot_id", nullable = false)
    private UUID newSlotId;

    @Column(name = "new_slot_label", length = 120)
    private String newSlotLabel;

    @Column(name = "admin_user_id")
    private UUID adminUserId;

    @Column(name = "admin_email", length = 254)
    private String adminEmail;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "appointment_version", nullable = false)
    private Integer appointmentVersion;

    public EventConfig getEvent() {
        return event;
    }

    public void setEvent(EventConfig event) {
        this.event = event;
    }

    public DonorRegistration getDonorRegistration() {
        return donorRegistration;
    }

    public void setDonorRegistration(DonorRegistration donorRegistration) {
        this.donorRegistration = donorRegistration;
    }

    public String getRegistrationReference() {
        return registrationReference;
    }

    public void setRegistrationReference(String registrationReference) {
        this.registrationReference = registrationReference;
    }

    public UUID getPreviousSlotId() {
        return previousSlotId;
    }

    public void setPreviousSlotId(UUID previousSlotId) {
        this.previousSlotId = previousSlotId;
    }

    public String getPreviousSlotLabel() {
        return previousSlotLabel;
    }

    public void setPreviousSlotLabel(String previousSlotLabel) {
        this.previousSlotLabel = previousSlotLabel;
    }

    public UUID getNewSlotId() {
        return newSlotId;
    }

    public void setNewSlotId(UUID newSlotId) {
        this.newSlotId = newSlotId;
    }

    public String getNewSlotLabel() {
        return newSlotLabel;
    }

    public void setNewSlotLabel(String newSlotLabel) {
        this.newSlotLabel = newSlotLabel;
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

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Integer getAppointmentVersion() {
        return appointmentVersion;
    }

    public void setAppointmentVersion(Integer appointmentVersion) {
        this.appointmentVersion = appointmentVersion;
    }
}

