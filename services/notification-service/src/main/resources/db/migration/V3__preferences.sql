CREATE TABLE preferences (
    user_id        varchar(100) PRIMARY KEY,
    locale         varchar(10)  NOT NULL,
    push_enabled   boolean      NOT NULL,
    sms_enabled    boolean      NOT NULL,
    email_enabled  boolean      NOT NULL,
    updated_at     timestamptz  NOT NULL
);
