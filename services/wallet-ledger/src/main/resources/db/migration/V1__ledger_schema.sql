-- Tables of the ledger. Amounts are whole numbers in the smallest unit of the currency.
-- Every table has tenant_id, and every unique key includes it, except the random ids (primary keys and
-- outbox_event.event_id). The unique keys on (tenant_id, id) exist for the foreign keys: a row can only
-- refer to a row of its own tenant.

CREATE TABLE account (
  id             uuid        NOT NULL PRIMARY KEY,
  tenant_id      text        NOT NULL,
  type           text        NOT NULL,
  owner_subject  text,
  wallet_number  text,
  currency       text        NOT NULL,
  allow_negative boolean     NOT NULL,
  created_at     timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT account_tenant_id_key UNIQUE (tenant_id, id),
  -- System accounts have neither value; empty values never collide.
  CONSTRAINT account_wallet_number_key UNIQUE (tenant_id, wallet_number),
  CONSTRAINT account_owner_subject_key UNIQUE (tenant_id, owner_subject),
  CONSTRAINT account_type_check CHECK (type IN ('USER_WALLET', 'SYSTEM_TEST_FUNDS')),
  CONSTRAINT account_owner_check
    CHECK ((type = 'USER_WALLET') = (owner_subject IS NOT NULL)
      AND (type = 'USER_WALLET') = (wallet_number IS NOT NULL)),
  CONSTRAINT account_wallet_number_check CHECK (wallet_number ~ '^[0-9]{10}$'),
  CONSTRAINT account_currency_check CHECK (currency ~ '^[A-Z]{3}$'),
  -- Test funds are the only accounts that may go below zero.
  CONSTRAINT account_allow_negative_check CHECK (allow_negative = (type = 'SYSTEM_TEST_FUNDS'))
);

CREATE UNIQUE INDEX account_test_funds_key ON account (tenant_id) WHERE type = 'SYSTEM_TEST_FUNDS';

CREATE TABLE ledger_transaction (
  id                      uuid        NOT NULL PRIMARY KEY,
  tenant_id               text        NOT NULL,
  kind                    text        NOT NULL,
  initiator_subject       text        NOT NULL,
  idempotency_key         text        NOT NULL,
  request_hash            text        NOT NULL,
  reverses_transaction_id uuid,
  note                    text,
  created_at              timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT ledger_transaction_tenant_id_key UNIQUE (tenant_id, id),
  CONSTRAINT ledger_transaction_idempotency_key UNIQUE (tenant_id, initiator_subject, idempotency_key),
  CONSTRAINT ledger_transaction_reversed_once_key UNIQUE (tenant_id, reverses_transaction_id),
  CONSTRAINT ledger_transaction_reverses_fkey
    FOREIGN KEY (tenant_id, reverses_transaction_id) REFERENCES ledger_transaction (tenant_id, id),
  CONSTRAINT ledger_transaction_kind_check CHECK (kind IN ('OPENING', 'TRANSFER', 'REVERSAL')),
  CONSTRAINT ledger_transaction_reverses_check
    CHECK ((kind = 'REVERSAL') = (reverses_transaction_id IS NOT NULL)),
  CONSTRAINT ledger_transaction_note_check CHECK (char_length(note) <= 140)
);

CREATE TABLE ledger_entry (
  id             uuid        NOT NULL PRIMARY KEY,
  tenant_id      text        NOT NULL,
  transaction_id uuid        NOT NULL,
  account_id     uuid        NOT NULL,
  direction      text        NOT NULL,
  amount         bigint      NOT NULL,
  created_at     timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT ledger_entry_transaction_fkey
    FOREIGN KEY (tenant_id, transaction_id) REFERENCES ledger_transaction (tenant_id, id),
  CONSTRAINT ledger_entry_account_fkey
    FOREIGN KEY (tenant_id, account_id) REFERENCES account (tenant_id, id),
  CONSTRAINT ledger_entry_direction_check CHECK (direction IN ('DEBIT', 'CREDIT')),
  CONSTRAINT ledger_entry_amount_check CHECK (amount > 0)
);

-- PostgreSQL does not index the columns of a foreign key by itself.
CREATE INDEX ledger_entry_transaction_idx ON ledger_entry (tenant_id, transaction_id);
CREATE INDEX ledger_entry_account_idx ON ledger_entry (tenant_id, account_id);

-- The sum of the entries of an account, credit minus debit, kept in the transaction that writes them.
CREATE TABLE account_balance (
  account_id uuid        NOT NULL PRIMARY KEY,
  tenant_id  text        NOT NULL,
  balance    bigint      NOT NULL,
  updated_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT account_balance_account_fkey
    FOREIGN KEY (tenant_id, account_id) REFERENCES account (tenant_id, id)
);

-- Events that wait to be sent to Kafka, written in the transaction of the change they report.
CREATE TABLE outbox_event (
  id           uuid        NOT NULL PRIMARY KEY,
  -- The order of sending. Assigned by the database when the row is inserted.
  seq          bigint      NOT NULL GENERATED ALWAYS AS IDENTITY,
  event_id     uuid        NOT NULL,
  tenant_id    text        NOT NULL,
  event_type   text        NOT NULL,
  message_key  text        NOT NULL,
  payload      bytea       NOT NULL,
  trace_parent text,
  created_at   timestamptz NOT NULL DEFAULT now(),
  published_at timestamptz,
  CONSTRAINT outbox_event_event_id_key UNIQUE (event_id)
);
