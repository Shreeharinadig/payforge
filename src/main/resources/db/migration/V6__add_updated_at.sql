-- When was each changeable row last saved? Immutable tables do not need this.
ALTER TABLE merchant ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now();
ALTER TABLE orders   ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now();
ALTER TABLE payment  ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now();

-- Rows that already exist were, as far as we know, last changed when they were created.
UPDATE merchant SET updated_at = created_at;
UPDATE orders   SET updated_at = created_at;
UPDATE payment  SET updated_at = created_at;
