-- Step 10: Event schedule lifecycle, appointment versioning, SMS/Email notification tracking.
-- Additive migration only; V1 through V4 remain completely untouched.

ALTER TABLE event_config
    ADD COLUMN venue_address VARCHAR(500);

ALTER TABLE event_config
    ADD COLUMN time_zone VARCHAR(60) NOT NULL DEFAULT 'Asia/Colombo';

ALTER TABLE event_config
    ADD COLUMN slot_duration_minutes INTEGER NOT NULL DEFAULT 30;

ALTER TABLE event_config
    ADD COLUMN schedule_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT';

ALTER TABLE event_config
    ADD COLUMN schedule_confirmed_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE event_config
    ADD CONSTRAINT chk_event_config_slot_duration CHECK (slot_duration_minutes > 0);

ALTER TABLE event_config
    ADD CONSTRAINT chk_event_config_schedule_status CHECK (schedule_status IN ('DRAFT', 'CONFIRMED'));

ALTER TABLE donor_registrations
    ADD COLUMN appointment_version INTEGER NOT NULL DEFAULT 0;

ALTER TABLE donor_registrations
    ADD COLUMN notification_consent BOOLEAN NOT NULL DEFAULT TRUE;

CREATE INDEX idx_donor_reg_event_status_order
    ON donor_registrations (event_id, status, created_at, id);

ALTER TABLE notification_jobs
    ADD COLUMN appointment_version INTEGER;

ALTER TABLE notification_jobs
    ADD COLUMN delivered_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE notification_jobs
    ADD COLUMN provider_name VARCHAR(40);

ALTER TABLE notification_jobs
    ADD COLUMN provider_status VARCHAR(80);

