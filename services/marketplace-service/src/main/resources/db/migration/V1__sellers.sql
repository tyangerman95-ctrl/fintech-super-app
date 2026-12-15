CREATE TABLE sellers (
    id                 uuid         PRIMARY KEY,
    user_id            varchar(100) NOT NULL UNIQUE,
    shop_name          varchar(100) NOT NULL,
    currency           char(3)      NOT NULL,
    escrow_account_id  uuid         NOT NULL UNIQUE,
    payout_account_id  uuid         NOT NULL,
    created_at         timestamptz  NOT NULL,
    request_id         varchar(100) NOT NULL,
    actor_id           varchar(100) NOT NULL
);

CREATE TABLE settlement_accounts (
    currency    char(3)     PRIMARY KEY,
    account_id  uuid        NOT NULL UNIQUE,
    created_at  timestamptz NOT NULL
);
