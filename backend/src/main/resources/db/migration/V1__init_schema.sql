-- Drops of Hope 2027 (FCSC SLIIT) - Initial Database Schema (Step 03)
-- Compatible with PostgreSQL 15+/18

CREATE TABLE event_config (
    id                           UUID                     NOT NULL,
    edition_year                 INTEGER                  NOT NULL,
    event_name                   VARCHAR(150)             NOT NULL,
    event_date                   DATE,
    start_time                   TIME,
    end_time                     TIME,
    venue                        VARCHAR(255),
    registration_open            BOOLEAN                  NOT NULL DEFAULT FALSE,
    auto_slot_allocation_enabled BOOLEAN                  NOT NULL DEFAULT TRUE,
    default_slot_capacity        INTEGER                  NOT NULL DEFAULT 20,
    notes                        VARCHAR(2000),
    created_at                   TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at                   TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_event_config PRIMARY KEY (id),
    CONSTRAINT uq_event_config_edition_year UNIQUE (edition_year),
    CONSTRAINT chk_event_config_capacity CHECK (default_slot_capacity > 0),
    CONSTRAINT chk_event_config_time_window CHECK (
        start_time IS NULL OR end_time IS NULL OR end_time > start_time
    )
);

CREATE TABLE time_slots (
    id              UUID                     NOT NULL,
    event_id        UUID                     NOT NULL,
    slot_label      VARCHAR(100),
    start_time      TIMESTAMP WITH TIME ZONE NOT NULL,
    end_time        TIMESTAMP WITH TIME ZONE NOT NULL,
    max_capacity    INTEGER                  NOT NULL,
    allocated_count INTEGER                  NOT NULL DEFAULT 0,
    active          BOOLEAN                  NOT NULL DEFAULT TRUE,
    version         BIGINT                   NOT NULL DEFAULT 0,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_time_slots PRIMARY KEY (id),
    CONSTRAINT fk_time_slots_event FOREIGN KEY (event_id)
        REFERENCES event_config (id) ON DELETE CASCADE,
    CONSTRAINT uq_time_slots_event_window UNIQUE (event_id, start_time, end_time),
    CONSTRAINT chk_time_slots_window CHECK (end_time > start_time),
    CONSTRAINT chk_time_slots_capacity CHECK (
        max_capacity > 0 AND allocated_count >= 0 AND allocated_count <= max_capacity
    )
);

CREATE INDEX idx_time_slots_availability
    ON time_slots (event_id, active, start_time, allocated_count, max_capacity);

CREATE TABLE donor_registrations (
    id               UUID                     NOT NULL,
    event_id         UUID                     NOT NULL,
    time_slot_id     UUID,
    full_name        VARCHAR(150)             NOT NULL,
    email            VARCHAR(254)             NOT NULL,
    phone            VARCHAR(30)              NOT NULL,
    date_of_birth    DATE                     NOT NULL,
    blood_group      VARCHAR(20),
    is_sliit_student BOOLEAN                  NOT NULL,
    it_number        VARCHAR(40),
    faculty          VARCHAR(80),
    academic_year    VARCHAR(20),
    semester         VARCHAR(20),
    consent_accepted BOOLEAN                  NOT NULL DEFAULT TRUE,
    status           VARCHAR(30)              NOT NULL,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_donor_registrations PRIMARY KEY (id),
    CONSTRAINT fk_donor_reg_event FOREIGN KEY (event_id)
        REFERENCES event_config (id) ON DELETE RESTRICT,
    CONSTRAINT fk_donor_reg_time_slot FOREIGN KEY (time_slot_id)
        REFERENCES time_slots (id) ON DELETE SET NULL,
    CONSTRAINT uq_donor_reg_event_email UNIQUE (event_id, email),
    CONSTRAINT chk_donor_reg_consent CHECK (consent_accepted = TRUE)
);

CREATE INDEX idx_donor_reg_event_status ON donor_registrations (event_id, status);
CREATE INDEX idx_donor_reg_time_slot ON donor_registrations (time_slot_id);
CREATE INDEX idx_donor_reg_it_number ON donor_registrations (it_number);

CREATE TABLE qr_tickets (
    id                    UUID                     NOT NULL,
    donor_registration_id UUID                     NOT NULL,
    token_hash            VARCHAR(64)              NOT NULL,
    status                VARCHAR(20)              NOT NULL,
    issued_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    checked_in_at         TIMESTAMP WITH TIME ZONE,
    expires_at            TIMESTAMP WITH TIME ZONE,
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_qr_tickets PRIMARY KEY (id),
    CONSTRAINT fk_qr_tickets_donor FOREIGN KEY (donor_registration_id)
        REFERENCES donor_registrations (id) ON DELETE CASCADE,
    CONSTRAINT uq_qr_tickets_donor UNIQUE (donor_registration_id),
    CONSTRAINT uq_qr_tickets_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_qr_tickets_status ON qr_tickets (status);

CREATE TABLE notification_jobs (
    id                    UUID                     NOT NULL,
    donor_registration_id UUID                     NOT NULL,
    channel               VARCHAR(20)              NOT NULL,
    recipient             VARCHAR(254)             NOT NULL,
    status                VARCHAR(20)              NOT NULL,
    retry_count           INTEGER                  NOT NULL DEFAULT 0,
    max_retries           INTEGER                  NOT NULL DEFAULT 3,
    next_attempt_at       TIMESTAMP WITH TIME ZONE,
    sent_at               TIMESTAMP WITH TIME ZONE,
    last_error            VARCHAR(500),
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_notification_jobs PRIMARY KEY (id),
    CONSTRAINT fk_notification_jobs_donor FOREIGN KEY (donor_registration_id)
        REFERENCES donor_registrations (id) ON DELETE CASCADE,
    CONSTRAINT chk_notification_retries CHECK (retry_count >= 0 AND max_retries > 0)
);

CREATE INDEX idx_notification_jobs_queue
    ON notification_jobs (status, next_attempt_at, created_at);
CREATE INDEX idx_notification_jobs_donor
    ON notification_jobs (donor_registration_id);
