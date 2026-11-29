package lk.doh.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Expiring one-time QR ticket redemption record linked to an email notification.
 * Stores ONLY cryptographic SHA-256 hashes of redemption and QR tokens — never plaintext secrets.
 */
@Entity
@Table(name = "qr_ticket_redemption_tokens")
public class QrTicketRedemptionToken extends BaseAuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "qr_ticket_id", nullable = false)
    private QrTicket qrTicket;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "notification_job_id")
    private NotificationJob notificationJob;

    @Column(name = "redemption_token_hash", nullable = false, unique = true, length = 64)
    private String redemptionTokenHash;

    @Column(name = "qr_token_hash", unique = true, length = 64)
    private String qrTokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "redeemed_at")
    private Instant redeemedAt;

    @Column(name = "revoked", nullable = false)
    private boolean revoked = false;

    @Column(name = "failed_attempts", nullable = false)
    private Integer failedAttempts = 0;

    public QrTicket getQrTicket() {
        return qrTicket;
    }

    public void setQrTicket(QrTicket qrTicket) {
        this.qrTicket = qrTicket;
    }

    public NotificationJob getNotificationJob() {
        return notificationJob;
    }

    public void setNotificationJob(NotificationJob notificationJob) {
        this.notificationJob = notificationJob;
    }

    public String getRedemptionTokenHash() {
        return redemptionTokenHash;
    }

    public void setRedemptionTokenHash(String redemptionTokenHash) {
        this.redemptionTokenHash = redemptionTokenHash;
    }

    public String getQrTokenHash() {
        return qrTokenHash;
    }

    public void setQrTokenHash(String qrTokenHash) {
        this.qrTokenHash = qrTokenHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Instant getRedeemedAt() {
        return redeemedAt;
    }

    public void setRedeemedAt(Instant redeemedAt) {
        this.redeemedAt = redeemedAt;
    }

    public boolean isRevoked() {
        return revoked;
    }

    public void setRevoked(boolean revoked) {
        this.revoked = revoked;
    }

    public Integer getFailedAttempts() {
        return failedAttempts;
    }

    public void setFailedAttempts(Integer failedAttempts) {
        this.failedAttempts = failedAttempts;
    }
}

