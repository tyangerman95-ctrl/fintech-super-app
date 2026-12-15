CREATE TABLE products (
    id           uuid          PRIMARY KEY,
    seller_id    uuid          NOT NULL REFERENCES sellers (id),
    title        varchar(200)  NOT NULL,
    description  varchar(2000),
    price        bigint        NOT NULL CHECK (price > 0),
    currency     char(3)       NOT NULL,
    stock        integer       NOT NULL CHECK (stock >= 0),
    created_at   timestamptz   NOT NULL,
    request_id   varchar(100)  NOT NULL,
    actor_id     varchar(100)  NOT NULL
);
