CREATE TABLE payment (
    id             uuid        PRIMARY KEY,
    order_id       uuid        NOT NULL,
    amount_minor   bigint      NOT NULL,
    currency       varchar(3)  NOT NULL,
    method         varchar(20) NOT NULL,
    status         varchar(20) NOT NULL,
    bank_reference varchar(100),
    created_at     timestamptz NOT NULL,
    version        bigint      NOT NULL,
    CONSTRAINT fk_payment_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT ck_payment_amount_positive CHECK (amount_minor > 0)
);

CREATE INDEX ix_payment_order ON payment (order_id);

-- Rule R2: an order has at most one payment that is in progress, unknown or captured.
-- A FAILED payment does not count, so the customer may try again.
-- This is a partial unique index: it only covers the rows that match the WHERE.
CREATE UNIQUE INDEX uq_payment_one_live_per_order
    ON payment (order_id)
    WHERE status IN ('PROCESSING', 'CAPTURED', 'UNKNOWN');

-- Refunds are never changed once created, so there is no version column.
CREATE TABLE refund (
    id           uuid        PRIMARY KEY,
    payment_id   uuid        NOT NULL,
    amount_minor bigint      NOT NULL,
    created_at   timestamptz NOT NULL,
    CONSTRAINT fk_refund_payment FOREIGN KEY (payment_id) REFERENCES payment (id),
    CONSTRAINT ck_refund_amount_positive CHECK (amount_minor > 0)
);

CREATE INDEX ix_refund_payment ON refund (payment_id);
