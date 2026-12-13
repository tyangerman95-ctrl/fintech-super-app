CREATE TABLE statement_lines (
    entry_id                 uuid        PRIMARY KEY,
    account_id               uuid        NOT NULL,
    counterparty_account_id  uuid        NOT NULL,
    ledger_transaction_id    uuid        NOT NULL,
    direction                varchar(6)  NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
    amount                   bigint      NOT NULL CHECK (amount > 0),
    currency                 char(3)     NOT NULL,
    posted_at                timestamptz NOT NULL
);

CREATE INDEX statement_lines_account_id_entry_id_idx ON statement_lines (account_id, entry_id);
