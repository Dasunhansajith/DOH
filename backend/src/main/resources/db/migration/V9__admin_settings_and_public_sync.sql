-- Step 14: Public registration settings, contact channels, and admin activity audit trail.
-- Additive migration only; V1 through V8 remain completely untouched.

ALTER TABLE event_config
    ADD COLUMN public_contact_email VARCHAR(254);

ALTER TABLE event_config
    ADD COLUMN public_contact_phone VARCHAR(40);

ALTER TABLE event_config
    ADD COLUMN registration_deadline TIMESTAMP WITH TIME ZONE;

ALTER TABLE event_config
    ADD COLUMN registration_announcement VARCHAR(1000);

CREATE TABLE admin_activity_audits (
    id            UUID                     NOT NULL,
    event_id      UUID,
    admin_user_id UUID,
    admin_email   VARCHAR(254)             NOT NULL,
    admin_name    VARCHAR(150),
    category      VARCHAR(40)              NOT NULL,
    action        VARCHAR(60)              NOT NULL,
    summary       VARCHAR(600)             NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_admin_activity_audits PRIMARY KEY (id),
    CONSTRAINT fk_admin_activity_event FOREIGN KEY (event_id)
        REFERENCES event_config (id) ON DELETE SET NULL,
    CONSTRAINT fk_admin_activity_user FOREIGN KEY (admin_user_id)
        REFERENCES admin_users (id) ON DELETE SET NULL
);

CREATE INDEX idx_admin_activity_audits_created
    ON admin_activity_audits (created_at DESC);

CREATE INDEX idx_admin_activity_audits_event_created
    ON admin_activity_audits (event_id, created_at DESC);
