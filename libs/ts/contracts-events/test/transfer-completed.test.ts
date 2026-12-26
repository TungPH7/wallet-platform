import { create, fromBinary, ScalarType, toBinary } from '@bufbuild/protobuf';
import { timestampFromDate } from '@bufbuild/protobuf/wkt';
import { type TransferCompleted, TransferCompletedSchema } from '@wallet-platform/contracts-events';
import { expect, test } from 'vitest';

test('the message has the agreed name, field numbers and types _IT20', () => {
  expect(TransferCompletedSchema.typeName).toBe('walletplatform.wallet.v1.TransferCompleted');
  expect(
    TransferCompletedSchema.fields.map((field) => [
      field.number,
      field.name,
      field.fieldKind === 'scalar' ? ScalarType[field.scalar] : field.message?.typeName,
    ]),
  ).toEqual(
    expect.arrayContaining([
      [1, 'event_id', 'STRING'],
      [2, 'tenant_id', 'STRING'],
      [3, 'transfer_id', 'STRING'],
      [4, 'from_wallet_number', 'STRING'],
      [5, 'to_wallet_number', 'STRING'],
      [6, 'sender_subject', 'STRING'],
      [7, 'recipient_subject', 'STRING'],
      [8, 'amount', 'INT64'],
      [9, 'currency', 'STRING'],
      [10, 'occurred_at', 'google.protobuf.Timestamp'],
    ]),
  );
});

test('the largest amount and the timestamp survive serialization _IT20', () => {
  const event: TransferCompleted = create(TransferCompletedSchema, {
    eventId: 'event-1',
    amount: BigInt(Number.MAX_SAFE_INTEGER),
    occurredAt: timestampFromDate(new Date('2027-01-15T08:00:00.123Z')),
  });

  expect(fromBinary(TransferCompletedSchema, toBinary(TransferCompletedSchema, event))).toEqual(event);
});
