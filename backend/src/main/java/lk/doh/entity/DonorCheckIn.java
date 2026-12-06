package lk.doh.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Persisted check-in audit record enforcing one check-in per donor and recording staff identity.
 * Separate from medical blood donation completion.
 */
@Entity
@Table(name = "donor_check_ins")
public class DonorCheckIn extends BaseAuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private EventConfig event;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "donor_registration_id", nullable = false, unique = true)
    private DonorRegistration donorRegistration;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "qr_ticket_id", nullable = false, unique = true)
    private QrTicket qrTicket;

    @Column(name = "registration_reference", nullable = false, length = 32)
    private String registrationReference;

    @Column(name = "ticket_reference", nullable = false, length = 32)
    private String ticketReference;

    @Column(name = "time_slot_id")
    private UUID timeSlotId;

    @Column(name = "slot_label", length = 120)
    private String slotLabel;

    @Column(name = "checked_in_by_admin_id")
    private UUID checkedInByAdminId;

    @Column(name = "checked_in_by_email", nullable = false, length = 254)
    private String checkedInByEmail;

    @Column(name = "checked_in_by_name", length = 150)
    private String checkedInByName;

    @Column(name = "checked_in_at", nullable = false)
    private Instant checkedInAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "check_in_method", nullable = false, length = 30)
    private CheckInMethod checkInMethod = CheckInMethod.QR_SCAN;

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

    public QrTicket getQrTicket() {
        return qrTicket;
    }

    public void setQrTicket(QrTicket qrTicket) {
        this.qrTicket = qrTicket;
    }

    public String getRegistrationReference() {
        return registrationReference;
    }

    public void setRegistrationReference(String registrationReference) {
        this.registrationReference = registrationReference;
    }

    public String getTicketReference() {
        return ticketReference;
    }

    public void setTicketReference(String ticketReference) {
        this.ticketReference = ticketReference;
    }

    public UUID getTimeSlotId() {
        return timeSlotId;
    }

    public void setTimeSlotId(UUID timeSlotId) {
        this.timeSlotId = timeSlotId;
    }

    public String getSlotLabel() {
        return slotLabel;
    }

    public void setSlotLabel(String slotLabel) {
        this.slotLabel = slotLabel;
    }

    public UUID getCheckedInByAdminId() {
        return checkedInByAdminId;
    }

    public void setCheckedInByAdminId(UUID checkedInByAdminId) {
        this.checkedInByAdminId = checkedInByAdminId;
    }

    public String getCheckedInByEmail() {
        return checkedInByEmail;
    }

    public void setCheckedInByEmail(String checkedInByEmail) {
        this.checkedInByEmail = checkedInByEmail;
    }

    public String getCheckedInByName() {
        return checkedInByName;
    }

    public void setCheckedInByName(String checkedInByName) {
        this.checkedInByName = checkedInByName;
    }

    public Instant getCheckedInAt() {
        return checkedInAt;
    }

    public void setCheckedInAt(Instant checkedInAt) {
        this.checkedInAt = checkedInAt;
    }

    public CheckInMethod getCheckInMethod() {
        return checkInMethod;
    }

    public void setCheckInMethod(CheckInMethod checkInMethod) {
        this.checkInMethod = checkInMethod;
    }
}
