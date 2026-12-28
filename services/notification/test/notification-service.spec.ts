import { type ChildProcess, spawn } from 'node:child_process';
import { createServer, type Server } from 'node:http';
import { fileURLToPath } from 'node:url';
import { timestampFromDate } from '@bufbuild/protobuf/wkt';
import type { INestApplication } from '@nestjs/common';
import { metrics } from '@opentelemetry/api';
import {
  AggregationTemporality,
  type DataPoint,
  InMemoryMetricExporter,
  MeterProvider,
  PeriodicExportingMetricReader,
} from '@opentelemetry/sdk-metrics';
import { Long, MongoClient } from 'mongodb';
import { afterAll, afterEach, beforeAll, beforeEach, expect, test, vi } from 'vitest';
import { startApplication } from '../src/application.js';
import { type NotificationConfig, readConfig } from '../src/config/notification-config.js';
import { NotificationRepository } from '../src/notifications/notification.repository.js';
import {
  APP_PASSWORD,
  APP_USERNAME,
  DATABASE,
  Environment,
  ENVIRONMENT_START_MS,
  freePort,
  PLATFORM_TOPIC,
  RecordingLogger,
} from './environment.js';

const SECOND = 1000;
/** Joining a group, or getting a message through, takes a second or two; the rest is for a busy machine. */
const EVENTUALLY = { timeout: 30 * SECOND, interval: 100 };
/** The longest test waits for four such events, and restarts MongoDB once. */
const TEST_MS = 180 * SECOND;
/** Leaving the group and closing connections, for every service a test has started. */
const CLEANUP_MS = 60 * SECOND;
/** The delay that the slow dependency tests put in front of the answers, and the limit they set below it. */
const DELAY_MS = 3000;
const SHORT_LIMIT_MS = '1000';
/** So many that a test which slows a dependency down never uses them up. */
const MANY_ATTEMPTS = '1000';

let environment: Environment;
let topic: string;
let groupId: string;
let cleanups: (() => Promise<unknown>)[];

beforeAll(async () => {
  environment = await Environment.start();
}, ENVIRONMENT_START_MS);

afterAll(() => environment?.stop(), CLEANUP_MS);

beforeEach(async () => {
  cleanups = [];
  topic = await environment.newTopic();
  groupId = `group-${crypto.randomUUID()}`;
}, TEST_MS);

afterEach(async () => {
  await environment.mongoProxy.reset();
  await environment.registryProxy.reset();
  for (const cleanup of cleanups.reverse()) await cleanup();
}, CLEANUP_MS);

async function variables(changes: Record<string, string> = {}): Promise<Record<string, string>> {
  return {
    NOTIFICATION_HTTP_PORT: String(await freePort()),
    WALLETPLATFORM_TENANTS_FILE: fileURLToPath(
      new URL('../../../test-fixtures/two-tenants/tenants.yaml', import.meta.url),
    ),
    NOTIFICATION_DB_URL: `mongodb://127.0.0.1:${environment.mongoProxy.port}/?directConnection=true`,
    NOTIFICATION_DB_NAME: DATABASE,
    NOTIFICATION_DB_APP_USERNAME: APP_USERNAME,
    NOTIFICATION_DB_APP_PASSWORD: APP_PASSWORD,
    SCHEMA_REGISTRY_URL: `http://127.0.0.1:${environment.registryProxy.port}`,
    KAFKA_BOOTSTRAP_SERVERS: environment.kafkaAddress,
    NOTIFICATION_CONSUMER_GROUP: groupId,
    NOTIFICATION_CONSUMER_TOPIC: topic,
    NOTIFICATION_CONSUMER_RETRY_BACKOFF_MS: '100',
    ...changes,
  };
}

interface RunningService {
  app: INestApplication;
  config: NotificationConfig;
  logger: RecordingLogger;
  onGiveUp: ReturnType<typeof vi.fn<() => void>>;
  health(path: 'live' | 'ready'): Promise<number>;
  stop(): Promise<void>;
}

async function startService(changes: Record<string, string> = {}): Promise<RunningService> {
  const config = readConfig(await variables(changes));
  const logger = new RecordingLogger();
  const onGiveUp = vi.fn<() => void>();
  const app = await startApplication(config, { onGiveUp, logger });
  let stopped: Promise<void> | undefined;
  const service: RunningService = {
    app,
    config,
    logger,
    onGiveUp,
    health: async (path) => (await fetch(`http://127.0.0.1:${config.http.port}/health/${path}`)).status,
    stop: () => (stopped ??= app.close()),
  };
  cleanups.push(service.stop);
  return service;
}

/** Waits until exactly `count` notifications match. */
const stored = (filter: Record<string, unknown>, count = 1) =>
  vi.waitFor(async () => {
    const found = await environment.storedNotifications(filter);
    expect(found).toHaveLength(count);
    return found;
  }, EVENTUALLY);

const committed = (offset: number) =>
  vi.waitFor(async () => expect(await environment.committedOffset(groupId, topic)).toBe(offset), EVENTUALLY);

function repository(changes: Partial<NotificationConfig['mongo']> = {}): NotificationRepository {
  const result = new NotificationRepository({
    url: `mongodb://127.0.0.1:${environment.mongoProxy.port}/?directConnection=true`,
    database: DATABASE,
    username: APP_USERNAME,
    password: APP_PASSWORD,
    timeoutMs: 10 * SECOND,
    ...changes,
  });
  cleanups.push(() => result.close());
  return result;
}

/** Collects the metrics of the services that start after it. Gives the value of the counter for each reason. */
function recordSkipped(): () => Promise<Record<string, number>> {
  const exporter = new InMemoryMetricExporter(AggregationTemporality.CUMULATIVE);
  const provider = new MeterProvider({ readers: [new PeriodicExportingMetricReader({ exporter })] });
  metrics.setGlobalMeterProvider(provider);
  cleanups.push(async () => {
    metrics.disable();
    await provider.shutdown();
  });
  return async () => {
    exporter.reset();
    await provider.forceFlush();
    const points = exporter
      .getMetrics()
      .flatMap((resource) => resource.scopeMetrics)
      .flatMap((scope) => scope.metrics)
      .filter((metric) => metric.descriptor.name === 'notification.events.skipped')
      .flatMap((metric): DataPoint<unknown>[] => metric.dataPoints);
    expect(points.every((point) => point.attributes['topic'] === topic)).toBe(true);
    return Object.fromEntries(points.map((point) => [String(point.attributes['reason']), Number(point.value)]));
  };
}

test('storesNotificationForRecipient_IT05', { timeout: TEST_MS }, async () => {
  // The topic and the schema exactly as the scripts of the slice make them.
  await startService({ NOTIFICATION_CONSUMER_TOPIC: PLATFORM_TOPIC });
  const event = await environment.publish(PLATFORM_TOPIC);

  const [document] = await stored({ _id: event.eventId });

  expect(document).toEqual({
    _id: event.eventId,
    tenantId: 'tenant-1',
    recipientSubject: 'recipient',
    type: 'TRANSFER_RECEIVED',
    amount: 150_000,
    currency: 'VND',
    fromWalletNumber: 'wallet-of-the-sender',
    createdAt: expect.any(Date) as Date,
  });
});

test('duplicateEventIsStoredOnce', { timeout: TEST_MS }, async () => {
  const service = await startService();
  const event = await environment.publish(topic);
  await environment.publish(topic, event);

  await committed(2);

  expect(await environment.storedNotifications({ _id: event.eventId })).toHaveLength(1);
  expect(service.logger.warnings).toEqual([]);
});

test('offsetIsCommittedOnlyAfterStore', { timeout: TEST_MS }, async () => {
  const service = await startService({ NOTIFICATION_CONSUMER_MAX_ATTEMPTS: MANY_ATTEMPTS });
  await environment.mongoProxy.disconnect();
  const event = await environment.publish(topic);

  await vi.waitFor(() => expect(service.logger.warnings.join()).toContain('attempt 1 of'), EVENTUALLY);
  expect(await environment.committedOffset(groupId, topic)).toBeUndefined();

  await environment.mongoProxy.reset();
  await stored({ _id: event.eventId });
  await committed(1);
});

test('consumerStopsWithoutCommitWhenRetriesAreExhausted', { timeout: TEST_MS }, async () => {
  const environmentOfProcess = await variables({
    NOTIFICATION_CONSUMER_MAX_ATTEMPTS: '3',
    NOTIFICATION_CONSUMER_RETRY_BACKOFF_MS: '100',
  });
  // The built program, as in the container: an exit code belongs to a process.
  const startProcess = (): { process: ChildProcess; output: () => string; ended: Promise<number | null> } => {
    const child = spawn(process.execPath, [fileURLToPath(new URL('../dist/main.js', import.meta.url))], {
      env: { ...process.env, ...environmentOfProcess },
    });
    let output = '';
    child.stdout.on('data', (chunk: Buffer) => (output += chunk.toString()));
    child.stderr.on('data', (chunk: Buffer) => (output += chunk.toString()));
    const ended = new Promise<number | null>((resolve) => child.on('exit', resolve));
    cleanups.push(async () => {
      child.kill();
      await ended;
    });
    return { process: child, output: () => output, ended };
  };
  await environment.stopMongo();
  cleanups.push(() => environment.startMongo().catch(() => undefined)); // fails when it runs, which is the usual case
  const event = await environment.publish(topic);

  const first = startProcess();
  const exitCode = await first.ended;

  expect(exitCode, first.output()).toBe(1);
  expect(first.output()).toContain('attempt 3 of 3 failed');
  expect(first.output()).not.toContain('attempt 4');
  expect(await environment.committedOffset(groupId, topic)).toBeUndefined();

  await environment.startMongo();
  await vi.waitFor(() => environment.storedNotifications({}), EVENTUALLY);
  startProcess();

  await stored({ _id: event.eventId });
  await committed(1);
  expect(await environment.storedNotifications({ _id: event.eventId })).toHaveLength(1);
});

test('eventsPublishedWhileStoppedArriveAfterRestart_IT22', { timeout: TEST_MS }, async () => {
  const recipientSubject = crypto.randomUUID();
  const service = await startService();
  await environment.publish(topic);
  await committed(1);
  await service.stop();

  for (let count = 0; count < 3; count++) await environment.publish(topic, { recipientSubject });
  await startService();

  await stored({ recipientSubject }, 3);
});

test('newConsumerGroupStartsFromEarliest_IT22', { timeout: TEST_MS }, async () => {
  const event = await environment.publish(topic);

  await startService();

  await stored({ _id: event.eventId });
});

test('slowMongoWriteTimesOutAndCountsAsFailedAttempt', { timeout: TEST_MS }, async () => {
  const direct = repository({ timeoutMs: Number(SHORT_LIMIT_MS) });
  await direct.ping();
  const service = await startService({
    NOTIFICATION_MONGO_TIMEOUT_MS: SHORT_LIMIT_MS,
    NOTIFICATION_CONSUMER_MAX_ATTEMPTS: MANY_ATTEMPTS,
  });
  await vi.waitFor(async () => expect(await service.health('ready')).toBe(200), EVENTUALLY);
  await environment.mongoProxy.delayAnswers(DELAY_MS);

  const start = performance.now();
  await expect(
    direct.insertIfAbsent({
      id: crypto.randomUUID(),
      tenantId: 'tenant-1',
      recipientSubject: 'recipient',
      type: 'TRANSFER_RECEIVED',
      amount: 1,
      currency: 'VND',
      fromWalletNumber: 'wallet',
      createdAt: new Date(),
    }),
  ).rejects.toThrow();
  expect(performance.now() - start).toBeLessThanOrEqual(1500);

  const event = await environment.publish(topic);
  await vi.waitFor(() => expect(service.logger.warnings.join()).toContain('attempt 2 of'), EVENTUALLY);
  expect(await environment.committedOffset(groupId, topic)).toBeUndefined();

  await environment.mongoProxy.reset();
  await committed(1);
  expect(await environment.storedNotifications({ _id: event.eventId })).toHaveLength(1);
});

test('slowSchemaRegistryIsRetriedNotSkipped', { timeout: TEST_MS }, async () => {
  const skipped = recordSkipped();
  await environment.registryProxy.delayAnswers(DELAY_MS);
  const service = await startService({
    NOTIFICATION_SCHEMA_REGISTRY_TIMEOUT_MS: SHORT_LIMIT_MS,
    NOTIFICATION_CONSUMER_MAX_ATTEMPTS: MANY_ATTEMPTS,
  });
  const event = await environment.publish(topic);

  await vi.waitFor(() => expect(service.logger.warnings.join()).toContain('attempt 2 of'), EVENTUALLY);
  expect(await environment.committedOffset(groupId, topic)).toBeUndefined();
  expect(await skipped()).toEqual({ undecodable: 0, invalid_content: 0 });

  await environment.registryProxy.reset();
  await stored({ _id: event.eventId });
  expect(await skipped()).toEqual({ undecodable: 0, invalid_content: 0 });
});

test('unusableRegistryAnswerIsRetriedNotSkipped', { timeout: TEST_MS }, async () => {
  // In front of the real registry, like a proxy that shows a maintenance page for a while.
  let maintenance = true;
  let pagesShown = 0;
  const front = createServer((request, response) => {
    if (maintenance) {
      pagesShown++;
      response.writeHead(200, { 'content-type': 'text/html' }).end('<html>maintenance</html>');
      return;
    }
    fetch(`http://127.0.0.1:${environment.registryProxy.port}${request.url}`)
      .then(async (answer) => response.writeHead(answer.status).end(await answer.text()))
      .catch(() => response.destroy());
  });
  const port = await freePort();
  await new Promise<void>((resolve) => front.listen(port, '127.0.0.1', resolve));
  cleanups.push(() => new Promise((resolve) => front.close(resolve).closeAllConnections()));
  const skipped = recordSkipped();
  const service = await startService({
    SCHEMA_REGISTRY_URL: `http://127.0.0.1:${port}`,
    NOTIFICATION_CONSUMER_MAX_ATTEMPTS: MANY_ATTEMPTS,
  });
  const first = await environment.publish(topic);
  const second = await environment.publish(topic);

  await vi.waitFor(() => expect(service.logger.warnings.join()).toContain('attempt 3 of'), EVENTUALLY);
  expect(pagesShown).toBeGreaterThan(1); // the page was not kept as the schema
  expect(await environment.committedOffset(groupId, topic)).toBeUndefined();
  expect(await skipped()).toEqual({ undecodable: 0, invalid_content: 0 });

  maintenance = false;
  await committed(2);
  expect(await environment.storedNotifications({ _id: first.eventId })).toHaveLength(1);
  expect(await environment.storedNotifications({ _id: second.eventId })).toHaveLength(1);
  expect(await skipped()).toEqual({ undecodable: 0, invalid_content: 0 });
  expect(service.logger.errors).toEqual([]);
});

test('messageWithAnAvroSchemaDoesNotBlockThePartition', { timeout: TEST_MS }, async () => {
  const skipped = recordSkipped();
  const service = await startService();
  const frame = Buffer.alloc(6);
  frame.writeInt32BE(await environment.registerAvroSchema(topic), 1);

  await environment.publishBytes(topic, frame);
  const next = await environment.publish(topic);

  await stored({ _id: next.eventId });
  await committed(2);
  expect(service.logger.errors).toEqual([expect.stringContaining('the schema is not a Protobuf one')]);
  expect(await skipped()).toEqual({ undecodable: 1, invalid_content: 0 });
});

test.each([
  ['no frame', Buffer.from('not a message')],
  ['an empty value', Buffer.alloc(0)],
  ['a schema id that the registry does not have', Buffer.from([0, 0x7f, 0xff, 0xff, 0xff, 0])],
  ['a negative schema id', Buffer.from([0, 0xff, 0xff, 0xff, 0xff, 0])],
  [
    'a schema GUID that the registry does not have',
    Buffer.concat([Buffer.from([1]), Buffer.alloc(16, 7), Buffer.from([0])]),
  ],
])('malformedMessageDoesNotBlockThePartition: %s', { timeout: TEST_MS }, async (_, value) => {
  const skipped = recordSkipped();
  const service = await startService();

  await environment.publishBytes(topic, value);
  const next = await environment.publish(topic);

  await stored({ _id: next.eventId });
  await committed(2);
  expect(service.logger.errors).toEqual([expect.stringContaining(`(topic ${topic}, partition 0, offset 0)`)]);
  expect(await skipped()).toEqual({ undecodable: 1, invalid_content: 0 });
});

test('skippedMetricStartsAtZero', { timeout: TEST_MS }, async () => {
  const skipped = recordSkipped();

  await startService();

  expect(await skipped()).toEqual({ undecodable: 0, invalid_content: 0 });
});

test('requiredIdsMustBeNonEmpty', { timeout: TEST_MS }, async () => {
  const skipped = recordSkipped();
  const service = await startService();
  const marker = `wallet-${crypto.randomUUID()}`;

  await environment.publish(topic, { fromWalletNumber: marker, recipientSubject: '' });
  await environment.publish(topic, { fromWalletNumber: marker, eventId: '' });
  await environment.publish(topic, { fromWalletNumber: marker, tenantId: '' });
  const next = await environment.publish(topic, { fromWalletNumber: marker });

  await stored({ _id: next.eventId });
  expect(await environment.storedNotifications({ fromWalletNumber: marker })).toHaveLength(1);
  expect(service.logger.errors).toEqual(
    ['recipient_subject', 'event_id', 'tenant_id'].map(
      (field, offset) =>
        `skipped a malformed message (topic ${topic}, partition 0, offset ${offset}): ${field} is empty`,
    ),
  );
  expect(await skipped()).toEqual({ undecodable: 0, invalid_content: 3 });
});

test('amountIsStoredAsInt64', { timeout: TEST_MS }, async () => {
  const recipientSubject = crypto.randomUUID();
  await startService();
  const event = await environment.publish(topic, { recipientSubject, amount: 150_000n });
  await stored({ _id: event.eventId });

  const longs = await environment.storedNotifications({ recipientSubject, amount: { $type: 'long' } });
  expect(longs.map((document) => document['_id'])).toEqual([event.eventId]);
  const [listed] = await repository().listForRecipient('tenant-1', recipientSubject, 10);
  expect(listed?.amount).toBe(150_000);
});

test('amountAboveSafeIntegerIsTreatedAsMalformed', { timeout: TEST_MS }, async () => {
  const recipientSubject = crypto.randomUUID();
  const service = await startService();
  await environment.publish(topic, { recipientSubject, amount: 9007199254740992n });
  const largest = await environment.publish(topic, { recipientSubject, amount: 9007199254740991n });

  await stored({ _id: largest.eventId, amount: Long.fromString('9007199254740991') });

  const listed = await repository().listForRecipient('tenant-1', recipientSubject, 10);
  expect(listed.map((notification) => notification.amount)).toEqual([9007199254740991]);
  expect(service.logger.errors).toEqual([expect.stringMatching(/partition 0, offset 0\): amount must be/)]);
});

test('senderGetsNoNotification', { timeout: TEST_MS }, async () => {
  const [senderSubject, recipientSubject] = [crypto.randomUUID(), crypto.randomUUID()];
  await startService();
  await environment.publish(topic, { senderSubject, recipientSubject });
  await stored({ recipientSubject });
  await committed(1);

  expect(await repository().listForRecipient('tenant-1', senderSubject, 10)).toEqual([]);
});

test('notificationKeepsTenantOfEvent', { timeout: TEST_MS }, async () => {
  const recipientSubject = crypto.randomUUID();
  await startService();
  const one = await environment.publish(topic, { recipientSubject, tenantId: 'tenant-1' });
  const two = await environment.publish(topic, { recipientSubject, tenantId: 'tenant-2' });
  await stored({ recipientSubject }, 2);

  const listed = async (tenantId: string) =>
    (await repository().listForRecipient(tenantId, recipientSubject, 10)).map(({ id }) => id);
  expect(await listed('tenant-1')).toEqual([one.eventId]);
  expect(await listed('tenant-2')).toEqual([two.eventId]);
});

test('createdAtIsOccurredAtOfTheEvent', { timeout: TEST_MS }, async () => {
  const recipientSubject = crypto.randomUUID();
  const anHourAgo = new Date(Date.now() - 3600 * SECOND);
  await startService();
  const older = await environment.publish(topic, { recipientSubject, occurredAt: timestampFromDate(anHourAgo) });
  const newer = await environment.publish(topic, { recipientSubject });
  await stored({ recipientSubject }, 2);

  const listed = await repository().listForRecipient('tenant-1', recipientSubject, 10);

  expect(listed.map(({ id }) => id)).toEqual([newer.eventId, older.eventId]);
  expect(listed[1]?.createdAt).toEqual(anHourAgo);
  expect(await repository().listForRecipient('tenant-1', recipientSubject, 1)).toHaveLength(1);
});

test('healthEndpointsReportReadiness', { timeout: TEST_MS }, async () => {
  const service = await startService();
  await vi.waitFor(async () => expect(await service.health('ready')).toBe(200), EVENTUALLY);
  expect(await service.health('live')).toBe(200);

  await environment.stopMongo();
  cleanups.push(() => environment.startMongo().catch(() => undefined)); // fails when it runs, which is the usual case

  expect(await service.health('ready')).toBe(503);
  expect(await service.health('live')).toBe(200);

  await environment.startMongo();
  await vi.waitFor(async () => expect(await service.health('ready')).toBe(200), EVENTUALLY);
});

test('answersWhileKafkaIsMissing', { timeout: TEST_MS }, async () => {
  const service = await startService({
    KAFKA_BOOTSTRAP_SERVERS: `127.0.0.1:${await freePort()}`,
    NOTIFICATION_SHUTDOWN_TIMEOUT_MS: '1000',
  });

  expect(await service.health('live')).toBe(200);
  expect(await service.health('ready')).toBe(503);
  // The gateway drops a connection that was idle for three seconds; this side must not be faster.
  expect((service.app.getHttpServer() as Server).keepAliveTimeout).toBeGreaterThan(3 * SECOND);

  const start = performance.now();
  await service.stop();
  // Docker and Kubernetes kill a process that is not gone in time; Docker after ten seconds.
  expect(performance.now() - start).toBeLessThan(5 * SECOND);
});

test('appUserCannotReachOtherDatabases', { timeout: TEST_MS }, async () => {
  await environment.insertAsRoot('other', 'things', { name: 'thing' });
  const client = new MongoClient(`mongodb://127.0.0.1:${environment.mongoProxy.port}/?directConnection=true`, {
    auth: { username: APP_USERNAME, password: APP_PASSWORD },
    authSource: DATABASE,
  });
  cleanups.push(() => client.close());

  await expect(client.db(DATABASE).collection('notifications').findOne()).resolves.not.toThrow();
  await expect(client.db('other').collection('things').findOne()).rejects.toThrow(/not authorized/);
  await expect(client.db('other').collection('things').insertOne({})).rejects.toThrow(/not authorized/);
});
