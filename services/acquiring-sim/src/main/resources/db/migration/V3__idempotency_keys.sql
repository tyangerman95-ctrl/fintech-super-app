CREATE TABLE idempotency_keys (
    idempotency_key  varchar(100) PRIMARY KEY,
    request_hash     char(64)     NOT NULL,
    status           varchar(20)  NOT NULL CHECK (status IN ('IN_PROGRESS', 'COMPLETED')),
    response_body    text,
    created_at       timestamptz  NOT NULL DEFAULT now(),
    claimed_at       timestamptz  NOT NULL DEFAULT now(),
    completed_at     timestamptz
);

CREATE INDEX idempotency_keys_created_at_idx ON idempotency_keys (created_at);
