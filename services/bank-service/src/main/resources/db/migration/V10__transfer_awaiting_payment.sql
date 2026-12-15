ALTER TABLE transfers ALTER COLUMN payment_id DROP NOT NULL;
ALTER TABLE transfers ADD COLUMN idempotency_key varchar(100);
ALTER TABLE transfers ADD COLUMN recovery_attempts integer NOT NULL DEFAULT 0;
ALTER TABLE transfers ADD COLUMN next_recovery_at timestamptz;

CREATE UNIQUE INDEX transfers_idempotency_key_idx ON transfers (idempotency_key);
CREATE INDEX transfers_recovery_due_idx ON transfers (next_recovery_at) WHERE payment_id IS NULL;
CREATE INDEX transfers_awaiting_payment_idx ON transfers (id) WHERE payment_id IS NULL;
