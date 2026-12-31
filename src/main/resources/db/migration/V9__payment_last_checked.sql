-- When the reconciliation job last asked the bank about an unfinished payment.
-- Least recently checked go first, so payments the bank cannot answer for do not block the rest.
ALTER TABLE payment ADD COLUMN last_checked_at timestamptz;

CREATE INDEX idx_payment_unfinished ON payment (last_checked_at, created_at)
    WHERE status IN ('PROCESSING', 'UNKNOWN');
