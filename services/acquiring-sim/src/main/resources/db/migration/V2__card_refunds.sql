CREATE TABLE card_refunds (
    id               uuid         PRIMARY KEY,
    card_payment_id  uuid         NOT NULL REFERENCES card_payments (id),
    amount           bigint       NOT NULL CHECK (amount > 0),
    created_at       timestamptz  NOT NULL,
    request_id       varchar(100) NOT NULL,
    actor_id         varchar(100) NOT NULL
);

CREATE INDEX card_refunds_card_payment_id_idx ON card_refunds (card_payment_id);
