CREATE TABLE clients (
    id          uuid         PRIMARY KEY,
    user_id     varchar(100) NOT NULL UNIQUE,
    phone       varchar(16)  NOT NULL UNIQUE,
    first_name  varchar(100) NOT NULL,
    last_name   varchar(100) NOT NULL,
    created_at  timestamptz  NOT NULL,
    request_id  varchar(100) NOT NULL,
    actor_id    varchar(100) NOT NULL
);
