-- Entries and transactions of the ledger are never changed or deleted; a mistake is corrected with a
-- REVERSAL transaction. Two layers keep it that way.

-- Layer 1: ledger_app, the account of the running application, gets only the rights it needs. On the
-- two ledger tables these are reading and inserting.
GRANT SELECT, INSERT ON account, ledger_transaction, ledger_entry, account_balance, outbox_event
  TO ledger_app;
GRANT UPDATE (balance, updated_at) ON account_balance TO ledger_app;
GRANT UPDATE (published_at) ON outbox_event TO ledger_app;

-- Layer 2: triggers, which also stop the owner of the tables. They fire once for each statement, even
-- when it matches no row, and also for TRUNCATE, which has no row triggers.
CREATE FUNCTION reject_ledger_change() RETURNS trigger
  LANGUAGE plpgsql
AS $$
BEGIN
  RAISE EXCEPTION 'table % is append-only: % is not allowed', TG_TABLE_NAME, TG_OP
    USING ERRCODE = 'restrict_violation';
END;
$$;

CREATE TRIGGER ledger_transaction_append_only
  BEFORE UPDATE OR DELETE OR TRUNCATE ON ledger_transaction
  FOR EACH STATEMENT EXECUTE FUNCTION reject_ledger_change();

CREATE TRIGGER ledger_entry_append_only
  BEFORE UPDATE OR DELETE OR TRUNCATE ON ledger_entry
  FOR EACH STATEMENT EXECUTE FUNCTION reject_ledger_change();
