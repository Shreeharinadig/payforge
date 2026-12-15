-- Login details live apart from the merchant, so a password hash is never loaded or returned by
-- accident. Merchants created before this have no row here and cannot log in.
CREATE TABLE merchant_credential (
    merchant_id   uuid         PRIMARY KEY
        CONSTRAINT fk_credential_merchant REFERENCES merchant (id) ON DELETE CASCADE,
    password_hash varchar(100) NOT NULL
);
