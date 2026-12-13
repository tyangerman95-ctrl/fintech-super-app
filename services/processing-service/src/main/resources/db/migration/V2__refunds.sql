CREATE TABLE refunds (
    id                     uuid         PRIMARY KEY,
    payment_id             uuid         NOT NULL REFERENCES payments (id),
    amount                 bigint       NOT NULL CHECK (amount > 0),
    currency               char(3)      NOT NULL,
    status                 varchar(20)  NOT NULL CHECK (status IN ('NEW', 'COMPLETED', 'FAILED')),
    ledger_transaction_id  uuid,
    failure_reason         varchar(500),
    attempts               integer      NOT NULL DEFAULT 0,
    next_attempt_at        timestamptz,
    created_at             timestamptz  NOT NULL,
    updated_at             timestamptz  NOT NULL,
    request_id             varchar(100) NOT NULL,
    actor_id               varchar(100) NOT NULL
);

CREATE INDEX refunds_payment_id_idx ON refunds (payment_id);
CREATE INDEX refunds_next_attempt_at_idx ON refunds (next_attempt_at) WHERE next_attempt_at IS NOT NULL;
