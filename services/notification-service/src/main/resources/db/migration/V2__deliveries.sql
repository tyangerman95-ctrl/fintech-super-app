CREATE TABLE deliveries (
    id               uuid          PRIMARY KEY,
    notification_id  uuid          NOT NULL REFERENCES notifications (id),
    channel          varchar(10)   NOT NULL,
    status           varchar(10)   NOT NULL,
    attempts         int           NOT NULL DEFAULT 0,
    next_attempt_at  timestamptz   NOT NULL,
    last_error       varchar(500),
    sent_at          timestamptz,
    created_at       timestamptz   NOT NULL,
    UNIQUE (notification_id, channel)
);

CREATE INDEX deliveries_due_idx ON deliveries (next_attempt_at) WHERE status = 'PENDING';
