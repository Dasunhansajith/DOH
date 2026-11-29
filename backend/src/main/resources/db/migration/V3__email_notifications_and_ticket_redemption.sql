-- Step 07: Email notification metadata, idempotency, and secure one-time QR ticket redemption tokens.
-- Additive migration only; V1 and V2 remain untouched.

ALTER TABLE notification_jobs
    ADD COLUMN notification_type VARCHAR(40) NOT NULL DEFAULT 'REGISTRATION_CONFIRMATION';

ALTER TABLE notification_jobs
    ADD COLUMN idempotency_key VARCHAR(160);

ALTER TABLE notification_jobs
    ADD COLUMN payload_metadata VARCHAR(1000);

ALTER TABLE notification_jobs
    ADD COLUMN provider_message_id VARCHAR(200);

ALTER TABLE notification_jobs
    ADD COLUMN delivery_attempt_started_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE notification_jobs
    ADD CONSTRAINT uq_notification_jobs_idempotency_key UNIQUE (idempotency_key);

CREATE INDEX idx_notification_jobs_type_status
    ON notification_jobs (notification_type, status, created_at);

CREATE TABLE qr_ticket_redemption_tokens (
    id                    UUID                     NOT NULL,
    qr_ticket_id          UUID                     NOT NULL,
    notification_job_id   UUID,
    redemption_token_hash VARCHAR(64)              NOT NULL,
    qr_token_hash         VARCHAR(64),
    expires_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    redeemed_at           TIMESTAMP WITH TIME ZONE,
    revoked               BOOLEAN                  NOT NULL DEFAULT FALSE,
    failed_attempts       INTEGER                  NOT NULL DEFAULT 0,
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_qr_ticket_redemption_tokens PRIMARY KEY (id),
    CONSTRAINT fk_redemption_qr_ticket FOREIGN KEY (qr_ticket_id)
        REFERENCES qr_tickets (id) ON DELETE CASCADE,
    CONSTRAINT fk_redemption_notification_job FOREIGN KEY (notification_job_id)
        REFERENCES notification_jobs (id) ON DELETE SET NULL,
    CONSTRAINT uq_redemption_token_hash UNIQUE (redemption_token_hash),
    CONSTRAINT uq_redemption_qr_token_hash UNIQUE (qr_token_hash),
    CONSTRAINT chk_redemption_failed_attempts CHECK (failed_attempts >= 0)
);

CREATE INDEX idx_redemption_qr_ticket_id ON qr_ticket_redemption_tokens (qr_ticket_id);
CREATE INDEX idx_redemption_notification_job ON qr_ticket_redemption_tokens (notification_job_id);

