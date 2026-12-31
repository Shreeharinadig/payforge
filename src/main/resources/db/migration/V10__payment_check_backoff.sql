-- Backoff for the reconciliation job: how often an unfinished payment has been checked, when it is
-- due again, and whether the job has given up and a person should look at it.
ALTER TABLE payment ADD COLUMN check_attempts integer NOT NULL DEFAULT 0;
ALTER TABLE payment ADD COLUMN next_check_at timestamptz;
ALTER TABLE payment ADD COLUMN needs_review boolean NOT NULL DEFAULT false;

DROP INDEX idx_payment_unfinished;
CREATE INDEX idx_payment_unfinished ON payment (next_check_at, created_at)
    WHERE status IN ('PROCESSING', 'UNKNOWN') AND NOT needs_review;
