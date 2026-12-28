import { create } from '@bufbuild/protobuf';
import { timestampNow } from '@bufbuild/protobuf/wkt';
import { Logger } from '@nestjs/common';
import { TransferCompletedSchema } from '@wallet-platform/contracts-events';
import { beforeAll, beforeEach, expect, test, vi } from 'vitest';
import { MalformedMessageError } from './malformed-message.error.js';
import { TransferEventsConsumer } from './transfer-events.consumer.js';

const config = { bootstrapServers: ['unused'], groupId: 'group', topic: 'topic', maxAttempts: 3, retryBackoffMs: 1 };
const incoming = { topic: 'topic', partition: 2, message: { offset: '41', value: Buffer.from('frame') } };
const event = create(TransferCompletedSchema, {
  eventId: 'event-1',
  tenantId: 'tenant-1',
  recipientSubject: 'recipient',
  amount: 1n,
  occurredAt: timestampNow(),
});

const decode = vi.fn();
const insertIfAbsent = vi.fn();
const increment = vi.fn();
const onGiveUp = vi.fn();
const commit = vi.fn();
let consumer: TransferEventsConsumer;

beforeAll(() => Logger.overrideLogger(false));
beforeEach(() => {
  vi.resetAllMocks();
  decode.mockResolvedValue(event);
  insertIfAbsent.mockResolvedValue(true);
  commit.mockResolvedValue(undefined);
  consumer = new TransferEventsConsumer(config, { decode }, { insertIfAbsent }, { increment }, 1000, onGiveUp);
});

test('commits after the notification is stored', async () => {
  await consumer.handleMessage(incoming, commit);

  expect(commit).toHaveBeenCalledOnce();
  expect(insertIfAbsent.mock.invocationCallOrder[0]).toBeLessThan(commit.mock.invocationCallOrder[0] ?? 0);
});

test('commits an event that was stored before', async () => {
  insertIfAbsent.mockResolvedValue(false);

  await consumer.handleMessage(incoming, commit);

  expect(commit).toHaveBeenCalledOnce();
});

test('counts and commits a malformed message without another attempt', async () => {
  decode.mockRejectedValue(new MalformedMessageError('undecodable', 'broken'));

  await consumer.handleMessage(incoming, commit);

  expect(decode).toHaveBeenCalledOnce();
  expect(increment).toHaveBeenCalledExactlyOnceWith('undecodable');
  expect(commit).toHaveBeenCalledOnce();
});

test('counts and logs a malformed message once when its commit fails at first', async () => {
  const logged = vi.spyOn(Logger.prototype, 'error');
  decode.mockRejectedValue(new MalformedMessageError('undecodable', 'broken'));
  commit.mockRejectedValueOnce(new Error('rebalance'));

  await consumer.handleMessage(incoming, commit);

  expect(commit).toHaveBeenCalledTimes(2);
  expect(increment).toHaveBeenCalledExactlyOnceWith('undecodable');
  expect(logged).toHaveBeenCalledExactlyOnceWith(
    'skipped a malformed message (topic topic, partition 2, offset 41): broken',
  );
});

test('does not count a malformed message whose offset is never committed', async () => {
  decode.mockRejectedValue(new MalformedMessageError('undecodable', 'broken'));
  commit.mockRejectedValue(new Error('no broker'));

  await expect(consumer.handleMessage(incoming, commit)).rejects.toThrow('no broker');

  expect(increment).not.toHaveBeenCalled();
  expect(onGiveUp).toHaveBeenCalledOnce();
});

test('tries again after a failed commit', async () => {
  commit.mockRejectedValueOnce(new Error('rebalance'));

  await consumer.handleMessage(incoming, commit);

  expect(commit).toHaveBeenCalledTimes(2);
  expect(onGiveUp).not.toHaveBeenCalled();
});

test('gives up once after the last attempt, commits nothing and takes no further message', async () => {
  insertIfAbsent.mockRejectedValue(new Error('no database'));

  await expect(consumer.handleMessage(incoming, commit)).rejects.toThrow('no database');
  await expect(consumer.handleMessage(incoming, commit)).rejects.toThrow();

  expect(insertIfAbsent).toHaveBeenCalledTimes(3);
  expect(onGiveUp).toHaveBeenCalledOnce();
  expect(commit).not.toHaveBeenCalled();
  expect(increment).not.toHaveBeenCalled();
});
