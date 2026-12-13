CREATE TABLE outbox (
    position      bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id            uuid         NOT NULL UNIQUE,
    topic         varchar(100) NOT NULL,
    event_key     varchar(100) NOT NULL,
    event_type    varchar(100) NOT NULL,
    message       text         NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    published_at  timestamptz
);

CREATE INDEX outbox_pending_idx ON outbox (position) WHERE published_at IS NULL;
CREATE INDEX outbox_published_at_idx ON outbox (published_at) WHERE published_at IS NOT NULL;
