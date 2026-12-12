-- Double-entry ledger. Every money movement is one ledger_transaction with two or more
-- entries. Debits and credits of a transaction must add up to the same amount (rule R5).
CREATE TABLE ledger_transaction (
    id           uuid        PRIMARY KEY,
    type         varchar(30) NOT NULL,
    reference_id uuid        NOT NULL, -- the payment or refund that caused it
    created_at   timestamptz NOT NULL,
    -- A payment or refund can be recorded in the ledger only once.
    CONSTRAINT uq_ledger_transaction_reference UNIQUE (type, reference_id)
);

CREATE TABLE ledger_entry (
    id             uuid        PRIMARY KEY,
    transaction_id uuid        NOT NULL,
    account        varchar(80) NOT NULL,
    direction      varchar(6)  NOT NULL,
    amount_minor   bigint      NOT NULL,
    currency       varchar(3)  NOT NULL,
    CONSTRAINT fk_ledger_entry_transaction FOREIGN KEY (transaction_id) REFERENCES ledger_transaction (id),
    CONSTRAINT ck_ledger_entry_direction CHECK (direction IN ('DEBIT', 'CREDIT')),
    CONSTRAINT ck_ledger_entry_amount_positive CHECK (amount_minor > 0)
);

CREATE INDEX ix_ledger_entry_transaction ON ledger_entry (transaction_id);

-- Rule R6: ledger rows are never updated or deleted. A mistake is fixed by adding
-- a new transaction that reverses it. A trigger is code that the database runs by itself.
CREATE FUNCTION ledger_forbid_change() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'ledger rows cannot be changed or deleted';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_ledger_transaction_immutable
    BEFORE UPDATE OR DELETE ON ledger_transaction
    FOR EACH ROW EXECUTE FUNCTION ledger_forbid_change();

CREATE TRIGGER trg_ledger_entry_immutable
    BEFORE UPDATE OR DELETE ON ledger_entry
    FOR EACH ROW EXECUTE FUNCTION ledger_forbid_change();
