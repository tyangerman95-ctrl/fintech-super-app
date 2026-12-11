CREATE USER accounts WITH PASSWORD 'accounts';
CREATE DATABASE accounts OWNER accounts;

CREATE USER processing WITH PASSWORD 'processing';
CREATE DATABASE processing OWNER processing;

CREATE USER bank WITH PASSWORD 'bank';
CREATE DATABASE bank OWNER bank;

CREATE USER notification WITH PASSWORD 'notification';
CREATE DATABASE notification OWNER notification;

REVOKE CONNECT ON DATABASE accounts, processing, bank, notification FROM PUBLIC;
GRANT CONNECT ON DATABASE accounts TO accounts;
GRANT CONNECT ON DATABASE processing TO processing;
GRANT CONNECT ON DATABASE bank TO bank;
GRANT CONNECT ON DATABASE notification TO notification;
