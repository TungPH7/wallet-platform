import { timestampDate } from '@bufbuild/protobuf/wkt';
import type { TransferCompleted } from '@wallet-platform/contracts-events';
import type { Notification } from '../notifications/notification.model.js';
import { MalformedMessageError } from './malformed-message.error.js';

const invalid = (field: string, rule: string): MalformedMessageError =>
  new MalformedMessageError('invalid_content', `${field} ${rule}`);

/** The notification for the recipient of a transfer. Fails with a MalformedMessageError that names the wrong field. */
export function notificationOf(event: TransferCompleted): Notification {
  if (event.eventId === '') throw invalid('event_id', 'is empty');
  if (event.tenantId === '') throw invalid('tenant_id', 'is empty');
  if (event.recipientSubject === '') throw invalid('recipient_subject', 'is empty');
  // Compared as bigint: above the limit a number would already have lost its last digits.
  if (event.amount < 1n || event.amount > BigInt(Number.MAX_SAFE_INTEGER)) {
    throw invalid('amount', `must be from 1 to ${Number.MAX_SAFE_INTEGER}`);
  }
  if (event.occurredAt === undefined) throw invalid('occurred_at', 'is missing');
  const createdAt = timestampDate(event.occurredAt);
  if (Number.isNaN(createdAt.getTime())) throw invalid('occurred_at', 'is not a time');

  return {
    id: event.eventId,
    tenantId: event.tenantId,
    recipientSubject: event.recipientSubject,
    type: 'TRANSFER_RECEIVED',
    amount: Number(event.amount),
    currency: event.currency,
    fromWalletNumber: event.fromWalletNumber,
    createdAt,
  };
}
