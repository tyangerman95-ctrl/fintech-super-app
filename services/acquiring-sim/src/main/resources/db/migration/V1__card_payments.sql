CREATE TABLE card_payments (
    id                  uuid         PRIMARY KEY,
    merchant_id         varchar(100) NOT NULL,
    merchant_reference  varchar(100) NOT NULL,
    card_token          varchar(50)  NOT NULL,
    amount              bigint       NOT NULL CHECK (amount > 0),
    currency            char(3)      NOT NULL,
    status              varchar(20)  NOT NULL CHECK (status IN ('PROCESSING', 'CAPTURED', 'DECLINED')),
    decline_reason      varchar(200),
    settles_at          timestamptz,
    refunded_amount     bigint       NOT NULL DEFAULT 0,
    created_at          timestamptz  NOT NULL,
    request_id          varchar(100) NOT NULL,
    actor_id            varchar(100) NOT NULL,
    UNIQUE (merchant_id, merchant_reference),
    CHECK (refunded_amount >= 0 AND refunded_amount <= amount)
);
