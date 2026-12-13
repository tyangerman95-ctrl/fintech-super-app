CREATE TABLE payments (
    id                     uuid         PRIMARY KEY,
    payer_account_id       uuid         NOT NULL,
    payee_account_id       uuid         NOT NULL,
    amount                 bigint       NOT NULL CHECK (amount > 0),
    currency               char(3)      NOT NULL,
    status                 varchar(20)  NOT NULL
        CHECK (status IN ('NEW', 'AUTHORIZED', 'CAPTURED', 'FAILED', 'COMPENSATING', 'COMPENSATED')),
    hold_id                uuid,
    ledger_transaction_id  uuid,
    refunded_amount        bigint       NOT NULL DEFAULT 0,
    failure_reason         varchar(500),
    attempts               integer      NOT NULL DEFAULT 0,
    next_attempt_at        timestamptz,
    created_at             timestamptz  NOT NULL,
    updated_at             timestamptz  NOT NULL,
    request_id             varchar(100) NOT NULL,
    actor_id               varchar(100) NOT NULL,
    CHECK (payer_account_id <> payee_account_id),
    CHECK (refunded_amount >= 0 AND refunded_amount <= amount)
);

CREATE INDEX payments_next_attempt_at_idx ON payments (next_attempt_at) WHERE next_attempt_at IS NOT NULL;
