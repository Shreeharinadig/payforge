-- Platform operators. Kept apart from merchants: an admin has no merchant record.
CREATE TABLE admin_account (
    id            uuid         PRIMARY KEY,
    email         varchar(254) NOT NULL CONSTRAINT uq_admin_email UNIQUE,
    password_hash varchar(100) NOT NULL,
    created_at    timestamptz  NOT NULL
);
