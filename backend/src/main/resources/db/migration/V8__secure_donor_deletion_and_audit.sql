-- Step 13: Secure soft-delete support on donor_registrations and immutable donor_deletion_audits log.
-- Additive migration only; V1 through V7 remain untouched.

ALTER TABLE donor_registrations
    DROP CONSTRAINT chk_donor_reg_status;

ALTER TABLE donor_registrations
    ADD CONSTRAINT chk_donor_reg_status
    CHECK (status IN ('CONFIRMED', 'PENDING_SLOT', 'WAITLISTED', 'CANCELLED', 'CHECKED_IN', 'DELETED'));

ALTER TABLE donor_registrations
    ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE donor_registrations
    ADD COLUMN deleted_by_admin_id UUID;

ALTER TABLE donor_registrations
    ADD COLUMN deleted_by_email VARCHAR(254);

ALTER TABLE donor_registrations
    ADD CONSTRAINT fk_donor_reg_deleted_by_admin FOREIGN KEY (deleted_by_admin_id)
        REFERENCES admin_users (id) ON DELETE SET NULL;

CREATE INDEX idx_donor_reg_event_status_deleted
    ON donor_registrations (event_id, status, deleted_at);

CREATE TABLE donor_deletion_audits (
    id                           UUID                     NOT NULL,
    event_id                     UUID,
    donor_registration_id        UUID                     NOT NULL,
    registration_reference       VARCHAR(32),
    admin_user_id                UUID,
    admin_email                  VARCHAR(254)             NOT NULL,
    admin_name                   VARCHAR(150),
    action                       VARCHAR(40)              NOT NULL,
    outcome                      VARCHAR(40)              NOT NULL,
    previous_status              VARCHAR(30),
    released_slot_id             UUID,
    released_slot_label          VARCHAR(120),
    invalidated_ticket_id        UUID,
    cancelled_notifications_count INTEGER                 NOT NULL DEFAULT 0,
    action_at                    TIMESTAMP WITH TIME ZONE NOT NULL,
    detail_note                  VARCHAR(500),
    created_at                   TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at                   TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_donor_deletion_audits PRIMARY KEY (id),
    CONSTRAINT fk_donor_del_audit_event FOREIGN KEY (event_id)
        REFERENCES event_config (id) ON DELETE SET NULL,
    CONSTRAINT fk_donor_del_audit_admin FOREIGN KEY (admin_user_id)
        REFERENCES admin_users (id) ON DELETE SET NULL
);

CREATE INDEX idx_donor_del_audit_donor
    ON donor_deletion_audits (donor_registration_id, action_at DESC);

CREATE INDEX idx_donor_del_audit_admin_time
    ON donor_deletion_audits (admin_user_id, action_at DESC);

CREATE INDEX idx_donor_del_audit_event_time
    ON donor_deletion_audits (event_id, action_at DESC);
