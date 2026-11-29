package lk.doh.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Outbound Email/SMS dispatch job record.
 * Never persists plaintext QR ticket tokens or sensitive transport credentials.
 */
@Entity
@Table(name = "notification_jobs")
public class NotificationJob extends BaseAuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "donor_registration_id", nullable = false)
    private DonorRegistration donorRegistration;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 20)
    private NotificationChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, length = 40)
    private NotificationType notificationType = NotificationType.REGISTRATION_CONFIRMATION;

    @Column(name = "idempotency_key", unique = true, length = 160)
    private String idempotencyKey;

    @Column(name = "recipient", nullable = false, length = 254)
    private String recipient;

    @Column(name = "payload_metadata", length = 1000)
    private String payloadMetadata;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private NotificationStatus status = NotificationStatus.PENDING;

    @Column(name = "retry_count", nullable = false)
    private Integer retryCount = 0;

    @Column(name = "max_retries", nullable = false)
    private Integer maxRetries = 3;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "delivery_attempt_started_at")
    private Instant deliveryAttemptStartedAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "provider_message_id", length = 200)
    private String providerMessageId;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "appointment_version")
    private Integer appointmentVersion;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "provider_name", length = 40)
    private String providerName;

    @Column(name = "provider_status", length = 80)
    private String providerStatus;

    public DonorRegistration getDonorRegistration() {
        return donorRegistration;
    }

    public void setDonorRegistration(DonorRegistration donorRegistration) {
        this.donorRegistration = donorRegistration;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public void setChannel(NotificationChannel channel) {
        this.channel = channel;
    }

    public String getRecipient() {
        return recipient;
    }

    public void setRecipient(String recipient) {
        this.recipient = recipient;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public void setStatus(NotificationStatus status) {
        this.status = status;
    }

    public Integer getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(Integer retryCount) {
        this.retryCount = retryCount;
    }

    public Integer getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(Integer maxRetries) {
        this.maxRetries = maxRetries;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public void setNextAttemptAt(Instant nextAttemptAt) {
        this.nextAttemptAt = nextAttemptAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public void setSentAt(Instant sentAt) {
        this.sentAt = sentAt;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    public NotificationType getNotificationType() {
        return notificationType;
    }

    public void setNotificationType(NotificationType notificationType) {
        this.notificationType = notificationType;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public String getPayloadMetadata() {
        return payloadMetadata;
    }

    public void setPayloadMetadata(String payloadMetadata) {
        this.payloadMetadata = payloadMetadata;
    }

    public Instant getDeliveryAttemptStartedAt() {
        return deliveryAttemptStartedAt;
    }

    public void setDeliveryAttemptStartedAt(Instant deliveryAttemptStartedAt) {
        this.deliveryAttemptStartedAt = deliveryAttemptStartedAt;
    }

    public String getProviderMessageId() {
        return providerMessageId;
    }

    public void setProviderMessageId(String providerMessageId) {
        this.providerMessageId = providerMessageId;
    }

    public Integer getAppointmentVersion() {
        return appointmentVersion;
    }

    public void setAppointmentVersion(Integer appointmentVersion) {
        this.appointmentVersion = appointmentVersion;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public void setDeliveredAt(Instant deliveredAt) {
        this.deliveredAt = deliveredAt;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public String getProviderStatus() {
        return providerStatus;
    }

    public void setProviderStatus(String providerStatus) {
        this.providerStatus = providerStatus;
    }
}

