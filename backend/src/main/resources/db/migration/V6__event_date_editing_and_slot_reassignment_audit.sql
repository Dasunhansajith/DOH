-- Event date optimistic concurrency version & immutable manual slot reassignment audit log.
-- Additive migration only; V1 through V5 remain untouched.

ALTER TABLE event_config
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

CREATE TABLE donor_slot_reassignment_audits (
    id                      UUID                     NOT NULL,
    event_id                UUID                     NOT NULL,
    donor_registration_id   UUID                     NOT NULL,
    registration_reference  VARCHAR(32)              NOT NULL,
    previous_slot_id        UUID,
    previous_slot_label     VARCHAR(120),
    new_slot_id             UUID                     NOT NULL,
    new_slot_label          VARCHAR(120),
    admin_user_id           UUID,
    admin_email             VARCHAR(254),
    reason                  VARCHAR(500),
    appointment_version     INTEGER                  NOT NULL,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_donor_slot_reassignment_audits PRIMARY KEY (id),
    CONSTRAINT fk_slot_audit_event FOREIGN KEY (event_id)
        REFERENCES event_config (id) ON DELETE CASCADE,
    CONSTRAINT fk_slot_audit_donor FOREIGN KEY (donor_registration_id)
        REFERENCES donor_registrations (id) ON DELETE CASCADE,
    CONSTRAINT fk_slot_audit_prev_slot FOREIGN KEY (previous_slot_id)
        REFERENCES time_slots (id) ON DELETE SET NULL,
    CONSTRAINT fk_slot_audit_new_slot FOREIGN KEY (new_slot_id)
        REFERENCES time_slots (id) ON DELETE CASCADE,
    CONSTRAINT fk_slot_audit_admin FOREIGN KEY (admin_user_id)
        REFERENCES admin_users (id) ON DELETE SET NULL,
    CONSTRAINT chk_slot_audit_appt_version CHECK (appointment_version >= 1)
);

CREATE INDEX idx_slot_audit_donor_created
    ON donor_slot_reassignment_audits (donor_registration_id, created_at DESC);

CREATE INDEX idx_slot_audit_event_created
    ON donor_slot_reassignment_audits (event_id, created_at DESC);

