-- Step 05/Enable Registration: Add PENDING_SLOT status constraint and idempotent 2027 event row
-- Note: V1__init_schema.sql is left untouched for Flyway migration history integrity.

ALTER TABLE donor_registrations
    ADD CONSTRAINT chk_donor_reg_status
    CHECK (status IN ('CONFIRMED', 'PENDING_SLOT', 'WAITLISTED', 'CANCELLED', 'CHECKED_IN'));

INSERT INTO event_config (
    id,
    edition_year,
    event_name,
    event_date,
    start_time,
    end_time,
    venue,
    registration_open,
    auto_slot_allocation_enabled,
    default_slot_capacity,
    notes,
    created_at,
    updated_at
)
SELECT
    '20270000-0000-4000-8000-000000002027',
    2027,
    'Drops of Hope 2027',
    NULL,
    NULL,
    NULL,
    NULL,
    FALSE,
    TRUE,
    20,
    'Official 2027 event date, time, and venue pending confirmation by FCSC — SLIIT.',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM event_config WHERE edition_year = 2027
);

