CREATE TABLE accounts (
    id           uuid         PRIMARY KEY,
    type         varchar(20)  NOT NULL CHECK (type IN ('CUSTOMER', 'SYSTEM')),
    currency     char(3)      NOT NULL,
    balance      bigint       NOT NULL DEFAULT 0,
    held_amount  bigint       NOT NULL DEFAULT 0 CHECK (held_amount >= 0),
    hot          boolean      NOT NULL DEFAULT false,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now(),
    request_id   varchar(100) NOT NULL,
    actor_id     varchar(100) NOT NULL,
    CONSTRAINT customer_available_balance_not_negative
        CHECK (type = 'SYSTEM' OR balance - held_amount >= 0)
);
