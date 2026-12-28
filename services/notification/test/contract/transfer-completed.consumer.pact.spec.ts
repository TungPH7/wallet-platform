import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { fromBinary } from '@bufbuild/protobuf';
import { Pact, SpecificationVersion } from '@pact-foundation/pact';
import { TransferCompletedSchema } from '@wallet-platform/contracts-events';
import { expect, test, vi } from 'vitest';
import { parse } from 'yaml';
import { TransferEventsConsumer } from '../../src/transfer-events/transfer-events.consumer.js';

const PLUGIN_VERSION = '0.8.1';
/** When the plugin is not on the disk, Pact downloads it inside the test. */
const PLUGIN_DOWNLOAD_MS = 120_000;

const pathOf = (path: string): string => fileURLToPath(new URL(path, import.meta.url));

interface SampleData {
  tenants: { tenantId: string; users: { id: string; walletNumber: string }[] }[];
}
const { tenantId, users } = (
  parse(readFileSync(pathOf('../../../../test-fixtures/two-tenants/sample-data.yaml'), 'utf8')) as SampleData
).tenants[0]!;
const [sender, recipient] = [users[0]!, users[1]!];

const eventId = '5f0c7c1e-0000-4000-8000-000000000001';
const amount = 150_000;
const currency = 'VND';
const occurredAt = new Date('2027-01-15T08:00:00Z');

const matching = (regex: string, example: string | number): string => `matching(regex, '${regex}', '${example}')`;
const NOT_EMPTY = '.+';
// Pact looks for the expression anywhere in the value, so without ^ and $ it would accept -5.
const ABOVE_ZERO = '^[1-9][0-9]*$';

/**
 * Only the fields that the service reads, each with what it needs of them. The forms of the currency and the wallet
 * number are those that the service promises its own clients (contracts/openapi/notification-v1.yaml).
 */
const expectedFields = {
  event_id: matching(NOT_EMPTY, eventId),
  tenant_id: matching(NOT_EMPTY, tenantId),
  recipient_subject: matching(NOT_EMPTY, recipient.id),
  amount: matching(ABOVE_ZERO, amount),
  currency: matching('^[A-Z]{3}$', currency),
  from_wallet_number: matching('^[0-9]{10}$', sender.walletNumber),
  // The seconds tell a missing time from a real one: a message without the field counts as zero seconds.
  occurred_at: { seconds: matching(ABOVE_ZERO, occurredAt.getTime() / 1000) },
};

test(
  'transferCompletedConsumerContract_IT21',
  async () => {
    const insertIfAbsent = vi.fn().mockResolvedValue(true);
    const consumer = new TransferEventsConsumer(
      { bootstrapServers: [], groupId: 'unused', topic: 'unused', maxAttempts: 1, retryBackoffMs: 0 },
      { decode: vi.fn() },
      { insertIfAbsent },
      { increment: vi.fn() },
      0,
      vi.fn(),
    );
    const pact = new Pact({
      consumer: 'notification',
      provider: 'wallet-ledger',
      spec: SpecificationVersion.SPECIFICATION_VERSION_V4,
      dir: pathOf('../../pacts'),
      logLevel: 'warn',
    });

    await pact
      .addAsynchronousInteraction()
      .usingPlugin({ plugin: 'protobuf', version: PLUGIN_VERSION })
      .expectsToReceive('a completed transfer')
      .withPluginContents(
        JSON.stringify({
          'pact:proto': pathOf('../../../../contracts/events/walletplatform/wallet/v1/transfer_completed.proto'),
          'pact:message-type': 'TransferCompleted',
          'pact:content-type': 'application/protobuf',
          ...expectedFields,
        }),
        'application/protobuf',
      )
      .executeTest(async (message) => {
        const bytes = Buffer.from(String(message.contents.content), 'base64');
        await consumer.handleEvent(fromBinary(TransferCompletedSchema, bytes));
      });

    expect(insertIfAbsent).toHaveBeenCalledExactlyOnceWith({
      id: eventId,
      tenantId,
      recipientSubject: recipient.id,
      type: 'TRANSFER_RECEIVED',
      amount,
      currency,
      fromWalletNumber: sender.walletNumber,
      createdAt: occurredAt,
    });
  },
  PLUGIN_DOWNLOAD_MS,
);
