import { create, type MessageInitShape } from '@bufbuild/protobuf';
import { timestampFromDate } from '@bufbuild/protobuf/wkt';
import { TransferCompletedSchema } from '@wallet-platform/contracts-events';
import { expect, test } from 'vitest';
import { MalformedMessageError } from './malformed-message.error.js';
import { notificationOf } from './transfer-notification.js';

const occurredAt = new Date('2027-01-15T08:00:00.123Z');

const event = (changes: MessageInitShape<typeof TransferCompletedSchema> = {}) =>
  create(TransferCompletedSchema, {
    eventId: 'event-1',
    tenantId: 'tenant-1',
    transferId: 'transfer-1',
    fromWalletNumber: 'wallet-1',
    toWalletNumber: 'wallet-2',
    senderSubject: 'sender',
    recipientSubject: 'recipient',
    amount: 150_000n,
    currency: 'VND',
    occurredAt: timestampFromDate(occurredAt),
    ...changes,
  });

test('the recipient is told who sent how much and when', () => {
  expect(notificationOf(event())).toEqual({
    id: 'event-1',
    tenantId: 'tenant-1',
    recipientSubject: 'recipient',
    type: 'TRANSFER_RECEIVED',
    amount: 150_000,
    currency: 'VND',
    fromWalletNumber: 'wallet-1',
    createdAt: occurredAt,
  });
});

test('the largest safe integer is accepted', () => {
  expect(notificationOf(event({ amount: 9007199254740991n })).amount).toBe(9007199254740991);
});

test.each([
  ['event_id is empty', { eventId: '' }],
  ['tenant_id is empty', { tenantId: '' }],
  ['recipient_subject is empty', { recipientSubject: '' }],
  ['amount must be from 1 to 9007199254740991', { amount: 9007199254740992n }],
  ['amount must be from 1 to 9007199254740991', { amount: 0n }],
  ['occurred_at is missing', { occurredAt: undefined }],
  ['occurred_at is not a time', { occurredAt: { seconds: 10n ** 15n } }],
])('refuses an event: %s (%o)', (message, changes) => {
  const refused = (): unknown => notificationOf(event(changes));

  expect(refused).toThrow(MalformedMessageError);
  expect(refused).toThrow(message);
});
