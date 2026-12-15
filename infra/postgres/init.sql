CREATE USER accounts WITH PASSWORD 'accounts';
CREATE DATABASE accounts OWNER accounts;

CREATE USER processing WITH PASSWORD 'processing';
CREATE DATABASE processing OWNER processing;

CREATE USER bank WITH PASSWORD 'bank';
CREATE DATABASE bank OWNER bank;

CREATE USER notification WITH PASSWORD 'notification';
CREATE DATABASE notification OWNER notification;

CREATE USER marketplace WITH PASSWORD 'marketplace';
CREATE DATABASE marketplace OWNER marketplace;

CREATE USER acquiring WITH PASSWORD 'acquiring';
CREATE DATABASE acquiring OWNER acquiring;

REVOKE CONNECT ON DATABASE accounts, processing, bank, notification, marketplace, acquiring FROM PUBLIC;
GRANT CONNECT ON DATABASE accounts TO accounts;
GRANT CONNECT ON DATABASE processing TO processing;
GRANT CONNECT ON DATABASE bank TO bank;
GRANT CONNECT ON DATABASE notification TO notification;
GRANT CONNECT ON DATABASE marketplace TO marketplace;
GRANT CONNECT ON DATABASE acquiring TO acquiring;
