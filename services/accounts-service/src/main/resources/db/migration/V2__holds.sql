CREATE TABLE holds (
    id          uuid         PRIMARY KEY,
    account_id  uuid         NOT NULL REFERENCES accounts (id),
    amount      bigint       NOT NULL CHECK (amount > 0),
    currency    char(3)      NOT NULL,
    status      varchar(20)  NOT NULL CHECK (status IN ('ACTIVE', 'CAPTURED', 'RELEASED')),
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now(),
    request_id  varchar(100) NOT NULL,
    actor_id    varchar(100) NOT NULL
);

CREATE INDEX holds_account_id_idx ON holds (account_id);
