-- Rule R4. One row per accepted request that carried an Idempotency-Key.
-- The key is scoped to a merchant, so two merchants may use the same key text.
CREATE TABLE idempotency_record (
    id              uuid         PRIMARY KEY,
    merchant_id     uuid         NOT NULL,
    idempotency_key varchar(64)  NOT NULL,
    request_hash    varchar(64)  NOT NULL, -- SHA-256 of what the request asked for
    resource_id     uuid         NOT NULL, -- the payment or refund that the first request created
    created_at      timestamptz  NOT NULL,
    CONSTRAINT fk_idempotency_merchant FOREIGN KEY (merchant_id) REFERENCES merchant (id),
    CONSTRAINT uq_idempotency_merchant_key UNIQUE (merchant_id, idempotency_key)
);
