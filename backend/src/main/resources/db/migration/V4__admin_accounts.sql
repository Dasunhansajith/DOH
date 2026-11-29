-- Step 08: Admin accounts table for organizer login and dashboard access.
-- Additive migration only; all prior migrations and donor/ticket records remain untouched.

CREATE TABLE admin_users (
    id             UUID                     NOT NULL,
    email          VARCHAR(254)             NOT NULL,
    full_name      VARCHAR(150)             NOT NULL,
    password_hash  VARCHAR(100)             NOT NULL,
    role           VARCHAR(30)              NOT NULL DEFAULT 'ROLE_ADMIN',
    active         BOOLEAN                  NOT NULL DEFAULT TRUE,
    last_login_at  TIMESTAMP WITH TIME ZONE,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_admin_users PRIMARY KEY (id),
    CONSTRAINT uq_admin_users_email UNIQUE (email)
);

CREATE INDEX idx_admin_users_active_email ON admin_users (active, email);

