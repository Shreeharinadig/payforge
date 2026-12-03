-- Never edit a migration after it has run. Add a new file instead.
CREATE TABLE merchant (
    id                  uuid         PRIMARY KEY,
    name                varchar(100) NOT NULL,
    email               varchar(254) NOT NULL,
    settlement_currency varchar(3)   NOT NULL,
    created_at          timestamptz  NOT NULL,
    version             bigint       NOT NULL,
    CONSTRAINT uq_merchant_email UNIQUE (email)
);
