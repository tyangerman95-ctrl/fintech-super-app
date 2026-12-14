CREATE TABLE notifications (
    id               uuid          PRIMARY KEY,
    idempotency_key  varchar(200)  NOT NULL UNIQUE,
    user_id          varchar(100)  NOT NULL,
    template         varchar(100)  NOT NULL,
    locale           varchar(10)   NOT NULL,
    title            varchar(200)  NOT NULL,
    body             varchar(1000) NOT NULL,
    requested_at     timestamptz   NOT NULL,
    created_at       timestamptz   NOT NULL,
    event_id         uuid          NOT NULL
);

CREATE INDEX notifications_user_idx ON notifications (user_id, id);
