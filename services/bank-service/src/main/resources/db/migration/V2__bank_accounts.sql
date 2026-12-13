CREATE TABLE bank_accounts (
    id          uuid         PRIMARY KEY,
    client_id   uuid         NOT NULL REFERENCES clients (id),
    currency    char(3)      NOT NULL,
    opened_at   timestamptz  NOT NULL,
    request_id  varchar(100) NOT NULL,
    actor_id    varchar(100) NOT NULL
);

CREATE INDEX bank_accounts_client_id_idx ON bank_accounts (client_id, opened_at);

CREATE TABLE funding_accounts (
    currency    char(3)      PRIMARY KEY,
    account_id  uuid         NOT NULL UNIQUE,
    created_at  timestamptz  NOT NULL
);

CREATE TABLE top_ups (
    id                     uuid         PRIMARY KEY,
    account_id             uuid         NOT NULL REFERENCES bank_accounts (id),
    amount                 bigint       NOT NULL CHECK (amount > 0),
    currency               char(3)      NOT NULL,
    ledger_transaction_id  uuid         NOT NULL UNIQUE,
    created_at             timestamptz  NOT NULL,
    request_id             varchar(100) NOT NULL,
    actor_id               varchar(100) NOT NULL
);

CREATE INDEX top_ups_account_id_idx ON top_ups (account_id);
