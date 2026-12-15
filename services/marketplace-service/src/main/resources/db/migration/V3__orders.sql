CREATE TABLE orders (
    id               uuid         PRIMARY KEY,
    buyer_id         varchar(100) NOT NULL,
    seller_id        uuid         NOT NULL REFERENCES sellers (id),
    product_id       uuid         NOT NULL REFERENCES products (id),
    product_title    varchar(200) NOT NULL,
    quantity         integer      NOT NULL CHECK (quantity > 0),
    amount           bigint       NOT NULL CHECK (amount > 0),
    currency         char(3)      NOT NULL,
    card_token       varchar(50)  NOT NULL,
    status           varchar(30)  NOT NULL
        CHECK (status IN ('CHARGING_CARD', 'RECORDING_PAYMENT', 'REVERSING_CHARGE', 'PAID', 'RETURNING_FUNDS',
                          'REFUNDING_CARD', 'PAYING_OUT', 'COMPLETED', 'REFUNDED', 'FAILED')),
    card_payment_id  uuid         UNIQUE,
    payment_id       uuid         UNIQUE,
    refund_id        uuid         UNIQUE,
    card_refund_id   uuid         UNIQUE,
    payout_id        uuid         UNIQUE,
    failure_reason   varchar(500),
    key_revision     integer      NOT NULL DEFAULT 0,
    attempts         integer      NOT NULL DEFAULT 0,
    next_attempt_at  timestamptz,
    last_error       varchar(500),
    created_at       timestamptz  NOT NULL,
    updated_at       timestamptz  NOT NULL,
    request_id       varchar(100) NOT NULL,
    actor_id         varchar(100) NOT NULL
);

CREATE INDEX orders_buyer_idx ON orders (buyer_id, id);
CREATE INDEX orders_seller_idx ON orders (seller_id, id);
CREATE INDEX orders_next_attempt_at_idx ON orders (next_attempt_at) WHERE next_attempt_at IS NOT NULL;
CREATE INDEX orders_needs_attention_idx ON orders (id)
    WHERE next_attempt_at IS NULL AND status NOT IN ('PAID', 'COMPLETED', 'REFUNDED', 'FAILED');
