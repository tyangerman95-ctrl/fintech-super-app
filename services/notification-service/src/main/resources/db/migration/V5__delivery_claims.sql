ALTER TABLE deliveries ADD COLUMN in_flight boolean NOT NULL DEFAULT false;
ALTER TABLE deliveries ADD COLUMN claimed_at timestamptz;

CREATE INDEX deliveries_attention_idx ON deliveries (status) WHERE status IN ('FAILED', 'UNCERTAIN');
