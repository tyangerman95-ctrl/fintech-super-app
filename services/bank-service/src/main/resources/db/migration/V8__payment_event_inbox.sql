CREATE TABLE payment_event_inbox (
    event_id          uuid          PRIMARY KEY,
    event_type        varchar(50)   NOT NULL,
    payment_id        uuid          NOT NULL,
    payer_account_id  uuid          NOT NULL,
    occurred_at       timestamptz   NOT NULL,
    status            varchar(20)   NOT NULL,
    attempts          int           NOT NULL DEFAULT 0,
    next_attempt_at   timestamptz   NOT NULL,
    last_error        varchar(500),
    received_at       timestamptz   NOT NULL,
    processed_at      timestamptz
);

CREATE INDEX payment_event_inbox_due_idx ON payment_event_inbox (next_attempt_at) WHERE status = 'PENDING';
CREATE INDEX payment_event_inbox_status_idx ON payment_event_inbox (status) WHERE status <> 'PROCESSED';
CREATE INDEX payment_event_inbox_processed_idx ON payment_event_inbox (processed_at) WHERE status = 'PROCESSED';
