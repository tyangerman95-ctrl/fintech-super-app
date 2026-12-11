CREATE TABLE ledger_transactions (
    id          uuid         PRIMARY KEY,
    hold_id     uuid         UNIQUE REFERENCES holds (id),
    created_at  timestamptz  NOT NULL,
    request_id  varchar(100) NOT NULL,
    actor_id    varchar(100) NOT NULL
);

CREATE TABLE entries (
    id              uuid        NOT NULL,
    transaction_id  uuid        NOT NULL REFERENCES ledger_transactions (id),
    account_id      uuid        NOT NULL REFERENCES accounts (id),
    direction       varchar(6)  NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
    amount          bigint      NOT NULL CHECK (amount > 0),
    currency        char(3)     NOT NULL,
    created_at      timestamptz NOT NULL,
    PRIMARY KEY (id, created_at)
) PARTITION BY RANGE (created_at);

CREATE INDEX entries_account_id_id_idx ON entries (account_id, id);
CREATE INDEX entries_transaction_id_idx ON entries (transaction_id);

CREATE TABLE entries_default PARTITION OF entries DEFAULT;

CREATE FUNCTION create_entry_partitions(months_ahead int) RETURNS void
LANGUAGE plpgsql AS $$
DECLARE
    first_month timestamp := date_trunc('month', now() AT TIME ZONE 'UTC');
    month_start timestamp;
BEGIN
    FOR i IN 0..months_ahead LOOP
        month_start := first_month + make_interval(months => i);
        EXECUTE format(
            'CREATE TABLE IF NOT EXISTS %I PARTITION OF entries FOR VALUES FROM (%L) TO (%L)',
            'entries_' || to_char(month_start, 'YYYY_MM'),
            month_start AT TIME ZONE 'UTC',
            (month_start + interval '1 month') AT TIME ZONE 'UTC');
    END LOOP;
END;
$$;

SELECT create_entry_partitions(3);
