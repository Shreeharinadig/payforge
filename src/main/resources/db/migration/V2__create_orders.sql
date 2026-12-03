-- "order" is a reserved word in SQL, so the table is called orders.
CREATE TABLE orders (
    id           uuid        PRIMARY KEY,
    merchant_id  uuid        NOT NULL,
    amount_minor bigint      NOT NULL,
    currency     varchar(3)  NOT NULL,
    status       varchar(20) NOT NULL,
    receipt      varchar(40),
    created_at   timestamptz NOT NULL,
    version      bigint      NOT NULL,
    CONSTRAINT fk_orders_merchant FOREIGN KEY (merchant_id) REFERENCES merchant (id),
    CONSTRAINT ck_orders_amount_positive CHECK (amount_minor > 0)
);

-- For listing one merchant's orders, newest first.
CREATE INDEX ix_orders_merchant_created ON orders (merchant_id, created_at DESC);
