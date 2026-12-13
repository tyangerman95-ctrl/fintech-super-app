CREATE TABLE transfers (
    id                   uuid         PRIMARY KEY,
    client_id            uuid         NOT NULL REFERENCES clients (id),
    from_account_id      uuid         NOT NULL REFERENCES bank_accounts (id),
    to_account_id        uuid         NOT NULL REFERENCES bank_accounts (id),
    recipient_client_id  uuid         NOT NULL REFERENCES clients (id),
    amount               bigint       NOT NULL CHECK (amount > 0),
    currency             char(3)      NOT NULL,
    payment_id           uuid         NOT NULL UNIQUE,
    created_at           timestamptz  NOT NULL,
    request_id           varchar(100) NOT NULL,
    actor_id             varchar(100) NOT NULL
);

CREATE INDEX transfers_client_id_idx ON transfers (client_id, id);
