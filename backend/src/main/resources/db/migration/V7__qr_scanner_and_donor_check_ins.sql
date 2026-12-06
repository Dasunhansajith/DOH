-- QR Scanner Check-in Audit Table enforcing one active check-in per donor and ticket.
-- Additive migration only; V1 through V6 remain completely untouched.

CREATE TABLE donor_check_ins (
    id                     UUID                     NOT NULL,
    event_id               UUID                     NOT NULL,
    donor_registration_id  UUID                     NOT NULL,
    qr_ticket_id           UUID                     NOT NULL,
    registration_reference VARCHAR(32)              NOT NULL,
    ticket_reference       VARCHAR(32)              NOT NULL,
    time_slot_id           UUID,
    slot_label             VARCHAR(120),
    checked_in_by_admin_id UUID,
    checked_in_by_email    VARCHAR(254)             NOT NULL,
    checked_in_by_name     VARCHAR(150),
    checked_in_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    check_in_method        VARCHAR(30)              NOT NULL DEFAULT 'QR_SCAN',
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_donor_check_ins PRIMARY KEY (id),
    CONSTRAINT fk_check_ins_event FOREIGN KEY (event_id)
        REFERENCES event_config (id) ON DELETE CASCADE,
    CONSTRAINT fk_check_ins_donor FOREIGN KEY (donor_registration_id)
        REFERENCES donor_registrations (id) ON DELETE CASCADE,
    CONSTRAINT fk_check_ins_ticket FOREIGN KEY (qr_ticket_id)
        REFERENCES qr_tickets (id) ON DELETE CASCADE,
    CONSTRAINT fk_check_ins_slot FOREIGN KEY (time_slot_id)
        REFERENCES time_slots (id) ON DELETE SET NULL,
    CONSTRAINT fk_check_ins_admin FOREIGN KEY (checked_in_by_admin_id)
        REFERENCES admin_users (id) ON DELETE SET NULL,
    CONSTRAINT uq_check_ins_donor UNIQUE (donor_registration_id),
    CONSTRAINT uq_check_ins_ticket UNIQUE (qr_ticket_id),
    CONSTRAINT chk_check_in_method CHECK (check_in_method IN ('QR_SCAN', 'MANUAL_ENTRY'))
);

CREATE INDEX idx_donor_check_ins_event_time
    ON donor_check_ins (event_id, checked_in_at DESC);

CREATE INDEX idx_donor_check_ins_event_slot
    ON donor_check_ins (event_id, time_slot_id);
