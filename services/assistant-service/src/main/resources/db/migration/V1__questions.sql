CREATE TABLE questions (
    id               uuid         PRIMARY KEY,
    user_id          varchar(64)  NOT NULL,
    idempotency_key  varchar(100) NOT NULL,
    text             text         NOT NULL,
    answer           text,
    aliases          jsonb        NOT NULL,
    status           varchar(16)  NOT NULL CHECK (status IN ('ANSWERING', 'ANSWERED', 'FAILED')),
    attempt          integer      NOT NULL,
    asked_at         timestamptz  NOT NULL,
    started_at       timestamptz  NOT NULL,
    answered_at      timestamptz,
    CHECK (status <> 'ANSWERED' OR answer IS NOT NULL),
    UNIQUE (user_id, idempotency_key)
);

CREATE INDEX questions_user_id_id_idx ON questions (user_id, id);
CREATE INDEX questions_asked_at_idx ON questions (asked_at);

CREATE TABLE daily_usage (
    user_id    varchar(64) NOT NULL,
    day        date        NOT NULL,
    questions  integer     NOT NULL CHECK (questions >= 0),
    PRIMARY KEY (user_id, day)
);

CREATE INDEX daily_usage_day_idx ON daily_usage (day);
