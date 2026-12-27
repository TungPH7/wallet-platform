-- The relay asks once for each event, and in every cycle, for the lowest number that is not sent yet. Sent
-- rows stay in the table, so without this index that question gets slower with every transfer.
CREATE INDEX outbox_event_unpublished_idx ON outbox_event (seq) WHERE published_at IS NULL;
