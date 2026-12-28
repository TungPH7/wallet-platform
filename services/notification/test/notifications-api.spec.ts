import { readFileSync } from 'node:fs';
import { mkdtemp, rm, writeFile } from 'node:fs/promises';
import { createServer, type IncomingHttpHeaders, request as httpRequest } from 'node:http';
import type { AddressInfo } from 'node:net';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { loadTenants, messageFor, statusOf, type TenantConfig } from '@wallet-platform/platform-support';
import {
  KEYCLOAK_HOOK_TIMEOUT_MS,
  startTwoTenantKeycloak,
  type TwoTenantKeycloak,
} from '@wallet-platform/test-support';
import { MongoClient } from 'mongodb';
import { Network, type StartedNetwork, type StartedTestContainer } from 'testcontainers';
import { afterAll, afterEach, beforeAll, beforeEach, expect, test, vi } from 'vitest';
import { parse, stringify } from 'yaml';
import { startApplication } from '../src/application.js';
import { readConfig } from '../src/config/notification-config.js';
import type { Notification } from '../src/notifications/notification.model.js';
import { NotificationRepository } from '../src/notifications/notification.repository.js';
import { NOTIFICATION_ERROR_CODES, ServiceError } from '../src/problem/service-error.js';
import {
  APP_PASSWORD,
  APP_USERNAME,
  DATABASE,
  type DependencyProxy,
  ENVIRONMENT_START_MS,
  freePort,
  RecordingLogger,
  startMongo,
  startToxiproxy,
} from './environment.js';
import { violations } from './openapi-contract.js';

const SECOND = 1000;
/** A request takes milliseconds, a token of Keycloak less than a second; the rest is for a busy machine. */
const TEST_MS = 60 * SECOND;
/** The delay in front of a slow dependency, the limit below it, and the time in which the answer has to come. */
const DELAY_MS = 3000;
const SHORT_LIMIT_MS = '1000';
const ANSWER_WITHIN_MS = 1500;
const PATH = '/v1/notifications';

interface SampleData {
  tenants: { tenantId: string; users: { id: string; username: string; walletNumber: string }[] }[];
}
interface User {
  tenantId: string;
  username: string;
  subject: string;
}

const samples = parse(
  readFileSync(new URL('../../../test-fixtures/two-tenants/sample-data.yaml', import.meta.url), 'utf8'),
) as SampleData;
const userOf = (tenant: number, user: number): User => {
  const { tenantId, users } = samples.tenants[tenant]!;
  return { tenantId, username: users[user]!.username, subject: users[user]!.id };
};
/** Two users of one tenant, and one of another tenant. */
const [user, colleague, stranger] = [userOf(0, 0), userOf(0, 1), userOf(1, 0)];

let keycloak: TwoTenantKeycloak;
let network: StartedNetwork;
let containers: StartedTestContainer[];
let mongoProxy: DependencyProxy;
let database: MongoClient;
let repository: NotificationRepository;
let service: RunningService;
let cleanups: (() => Promise<unknown>)[];

beforeAll(async () => {
  keycloak = await startTwoTenantKeycloak({ withUsers: true });
}, KEYCLOAK_HOOK_TIMEOUT_MS);

beforeAll(async () => {
  containers = [];
  network = await new Network().start();
  containers.push(await startMongo(network));
  const { toxiproxy, proxy } = await startToxiproxy(network);
  containers.unshift(toxiproxy);
  mongoProxy = await proxy('mongodb', 8666, 'mongodb:27017');
  database = new MongoClient(mongoUrl(), {
    auth: { username: APP_USERNAME, password: APP_PASSWORD },
    authSource: DATABASE,
  });
  repository = new NotificationRepository({
    url: mongoUrl(),
    database: DATABASE,
    username: APP_USERNAME,
    password: APP_PASSWORD,
    timeoutMs: 10 * SECOND,
  });
  service = await startService();
}, ENVIRONMENT_START_MS);

afterAll(async () => {
  await service?.stop();
  await repository?.close();
  await database?.close();
  for (const container of containers ?? []) await container.stop();
  await network?.stop();
  await keycloak?.stop();
}, TEST_MS);

beforeEach(async () => {
  cleanups = [];
  await database.db(DATABASE).collection('notifications').deleteMany({});
}, TEST_MS);

afterEach(async () => {
  await mongoProxy.reset();
  for (const cleanup of cleanups.reverse()) await cleanup();
}, TEST_MS);

const mongoUrl = (): string => `mongodb://127.0.0.1:${mongoProxy.port}/?directConnection=true`;

interface RunningService {
  port: number;
  logger: RecordingLogger;
  stop(): Promise<void>;
}

/** The whole service, with a Kafka that is not there: reading does not need it. */
async function startService(changes: Record<string, string> = {}): Promise<RunningService> {
  const config = readConfig({
    NOTIFICATION_HTTP_PORT: String(await freePort()),
    WALLETPLATFORM_TENANTS_FILE: keycloak.tenantsFile,
    NOTIFICATION_DB_URL: mongoUrl(),
    NOTIFICATION_DB_NAME: DATABASE,
    NOTIFICATION_DB_APP_USERNAME: APP_USERNAME,
    NOTIFICATION_DB_APP_PASSWORD: APP_PASSWORD,
    SCHEMA_REGISTRY_URL: `http://127.0.0.1:${await freePort()}`,
    KAFKA_BOOTSTRAP_SERVERS: `127.0.0.1:${await freePort()}`,
    NOTIFICATION_CONSUMER_GROUP: 'group',
    NOTIFICATION_CONSUMER_TOPIC: 'topic',
    NOTIFICATION_SHUTDOWN_TIMEOUT_MS: '1000',
    ...changes,
  });
  const logger = new RecordingLogger();
  const app = await startApplication(config, { onGiveUp: vi.fn(), logger });
  return { port: config.http.port, logger, stop: () => app.close() };
}

async function startServiceForThisTest(changes: Record<string, string>): Promise<RunningService> {
  const started = await startService(changes);
  cleanups.push(started.stop);
  return started;
}

interface Answer {
  status: number;
  headers: IncomingHttpHeaders;
  body: unknown;
  /** The error code, when there is one. */
  code: unknown;
}

/** Sends the path as it is written, which fetch does not. */
function send(
  path: string,
  { to = service, method = 'GET', headers = {} }: SendOptions & { method?: string } = {},
): Promise<Answer> {
  return new Promise((resolve, reject) => {
    const request = httpRequest({ host: '127.0.0.1', port: to.port, path, method, headers }, (response) => {
      let text = '';
      response.setEncoding('utf8');
      response.on('data', (chunk: string) => (text += chunk));
      response.on('error', reject);
      response.on('end', () => {
        const body: unknown = text === '' ? undefined : JSON.parse(text);
        const code = (body as { code?: unknown } | undefined)?.code;
        resolve({ status: response.statusCode ?? 0, headers: response.headers, body, code });
      });
    });
    request.on('error', reject);
    request.end();
  });
}

interface SendOptions {
  to?: RunningService;
  headers?: Record<string, string | string[]>;
}

/** Every answer of the operation goes through here, and has to be one that the contract describes. */
async function list(token: string | undefined, query = '', options: SendOptions = {}): Promise<Answer> {
  const authorization: Record<string, string> = token === undefined ? {} : { Authorization: `Bearer ${token}` };
  const answer = await send(PATH + query, { ...options, headers: { ...authorization, ...options.headers } });
  expect(violations(PATH, answer.status, answer.headers['content-type'] ?? '', answer.body)).toEqual([]);
  expect(answer.headers['cache-control']).toBe('no-store');
  return answer;
}

const tokenOf = ({ tenantId, username }: User): Promise<string> => keycloak.tokenFor(tenantId, username);
const idsOf = ({ body }: Answer): string[] => (body as { items: { id: string }[] }).items.map(({ id }) => id);

/** Stores a notification for the user, `age` seconds old. */
async function store({ tenantId, subject }: User, age = 0): Promise<Notification> {
  const notification: Notification = {
    id: crypto.randomUUID(),
    tenantId,
    recipientSubject: subject,
    type: 'TRANSFER_RECEIVED',
    amount: 150_000,
    currency: 'VND',
    fromWalletNumber: samples.tenants[0]!.users[1]!.walletNumber,
    createdAt: new Date(Date.now() - age * SECOND),
  };
  await repository.insertIfAbsent(notification);
  return notification;
}

function expectUnauthenticated(answer: Answer, challenge: string): void {
  expect(answer).toMatchObject({ status: 401, code: 'UNAUTHENTICATED' });
  expect(answer.headers['www-authenticate']).toBe(challenge);
}

/** A tenants file with other addresses for the calls of the service. The issuers stay as they are. */
async function tenantsFileWith(internalUrlOf: (tenant: TenantConfig) => string): Promise<string> {
  const tenants = loadTenants(keycloak.tenantsFile).map((tenant) => ({
    ...tenant,
    issuerInternalUrl: internalUrlOf(tenant),
  }));
  const directory = await mkdtemp(join(tmpdir(), 'wallet-platform-notification-test-'));
  cleanups.push(() => rm(directory, { recursive: true, force: true }));
  const file = join(directory, 'tenants.yaml');
  await writeFile(file, stringify({ walletplatform: { tenants } }));
  return file;
}

test('returnsOwnNotificationsNewestFirst_IT05', { timeout: TEST_MS }, async () => {
  const middle = await store(user, 20);
  const oldest = await store(user, 30);
  const newest = await store(user, 10);

  const answer = await list(await tokenOf(user));

  expect(answer.status).toBe(200);
  // Exactly these fields: neither the tenant nor the subject is in the contract.
  expect(answer.body).toEqual({
    items: [newest, middle, oldest].map(({ id, createdAt }) => ({
      id,
      type: 'TRANSFER_RECEIVED',
      amount: 150_000,
      currency: 'VND',
      fromWalletNumber: newest.fromWalletNumber,
      createdAt: createdAt.toISOString(),
    })),
  });
});

test('doesNotReturnOtherUsersNotifications', { timeout: TEST_MS }, async () => {
  await store(colleague);
  const own = await store(user);

  expect(idsOf(await list(await tokenOf(user)))).toEqual([own.id]);
});

test('doesNotReturnOtherTenantsNotifications', { timeout: TEST_MS }, async () => {
  // The same subject in the other tenant.
  await store({ ...user, tenantId: stranger.tenantId });
  expect(await list(await tokenOf(user))).toMatchObject({ status: 200, body: { items: [] } });

  const own = await store(user);
  expect(idsOf(await list(await tokenOf(user)))).toEqual([own.id]);

  // A caller of the other tenant is known by that tenant's keys, and does not see the first tenant.
  const theirs = await store(stranger);
  await store({ ...stranger, tenantId: user.tenantId });
  expect(idsOf(await list(await tokenOf(stranger)))).toEqual([theirs.id]);
});

test('noTokenIs401', { timeout: TEST_MS }, async () => {
  expectUnauthenticated(await list(undefined), 'Bearer');
  expectUnauthenticated(await list(undefined, '', { headers: { Authorization: 'Basic YTpi' } }), 'Bearer');

  // A token belongs in the Authorization header and nowhere else.
  const token = await tokenOf(user);
  expectUnauthenticated(await list(undefined, `?access_token=${token}`), 'Bearer');
  expectUnauthenticated(await list(undefined, '', { headers: { Cookie: `access_token=${token}` } }), 'Bearer');
});

test.each(['Bearer', 'Bearer ', 'Bearer a b', 'Bearer x', 'bearer {}'])(
  'malformedTokenIs401: %j',
  { timeout: TEST_MS },
  async (header) => {
    const answer = await list(undefined, '', { headers: { Authorization: header } });
    expectUnauthenticated(answer, 'Bearer error="invalid_token"');
  },
);

test('secondAuthorizationHeaderIs401', { timeout: TEST_MS }, async () => {
  const good = `Bearer ${await tokenOf(user)}`;
  for (const headers of [
    [good, good],
    [good, 'Bearer x'],
  ]) {
    const answer = await list(undefined, '', { headers: { Authorization: headers } });
    expectUnauthenticated(answer, 'Bearer error="invalid_token"');
  }
  expect(await list(undefined, '', { headers: { Authorization: good.replace('Bearer', 'bearer') } })).toMatchObject({
    status: 200,
  });
});

test('untrustedIssuerIs401', { timeout: TEST_MS }, async () => {
  expectUnauthenticated(await list(await keycloak.untrustedIssuerToken()), 'Bearer error="invalid_token"');
});

test('wrongAudienceIs401', { timeout: TEST_MS }, async () => {
  const token = await keycloak.tokenFor(user.tenantId, user.username, 'no-audience');
  expectUnauthenticated(await list(token), 'Bearer error="invalid_token"');
});

test('refusedTokenWritesNothingOfItselfIntoTheLog', { timeout: TEST_MS }, async () => {
  const own = await startServiceForThisTest({});
  const [, claims, signature] = (await tokenOf(user)).split('.');
  // Unsigned: the library reads `crit` before it checks the signature, and names what it does not know.
  const header = Buffer.from(JSON.stringify({ alg: 'RS256', crit: ['x\nforged line'] })).toString('base64url');

  expectUnauthenticated(
    await list(`${header}.${claims}.${signature}`, '', { to: own }),
    'Bearer error="invalid_token"',
  );

  expect(own.logger.debugs).toEqual(['refused a token: ERR_JOSE_NOT_SUPPORTED']);
  expect([...own.logger.warnings, ...own.logger.errors].join()).not.toContain('forged');
});

test('expiredTokenIs401', { timeout: TEST_MS }, async () => {
  const token = await keycloak.tokenFor(user.tenantId, user.username, 'expired');
  await sleep(6 * SECOND); // the clocks may differ by five seconds
  expectUnauthenticated(await list(token), 'Bearer error="invalid_token"');
});

test('limitOutOfRangeIs400', { timeout: TEST_MS }, async () => {
  const token = await tokenOf(user);
  const wrong = ['0', '101', '-1', '1.5', '1e1', '', '%205', '05', 'x', '%zz', '99999999999', '5&limit=6'];
  for (const limit of wrong) {
    expect(await list(token, `?limit=${limit}`), limit).toMatchObject({ status: 400, code: 'INVALID_LIMIT' });
  }
  for (const limit of ['1', '100']) {
    expect(await list(token, `?limit=${limit}`), limit).toMatchObject({ status: 200 });
  }
});

test('limitIsTwentyUnlessTheCallerSaysOtherwise', { timeout: TEST_MS }, async () => {
  const stored: Notification[] = [];
  for (let age = 0; age < 21; age++) stored.push(await store(user, age));
  const newest = stored.map(({ id }) => id);
  const token = await tokenOf(user);

  expect(idsOf(await list(token))).toEqual(newest.slice(0, 20));
  expect(idsOf(await list(token, '?limit=2'))).toEqual(newest.slice(0, 2));
  expect(idsOf(await list(token, '?limit=100'))).toEqual(newest);
});

test('slowMongoReturnsDependencyTimeoutWithinConfiguredTime', { timeout: TEST_MS }, async () => {
  const limited = await startServiceForThisTest({ NOTIFICATION_MONGO_TIMEOUT_MS: SHORT_LIMIT_MS });
  const token = await tokenOf(user);
  expect(await list(token, '', { to: limited })).toMatchObject({ status: 200 });
  await mongoProxy.delayAnswers(DELAY_MS);

  const start = performance.now();
  const answer = await list(token, '', { to: limited });
  const time = performance.now() - start;

  expect(answer).toMatchObject({ status: 503, code: 'DEPENDENCY_TIMEOUT' });
  expect(time).toBeLessThanOrEqual(ANSWER_WITHIN_MS);
  expect(time).toBeGreaterThan(Number(SHORT_LIMIT_MS) * 0.9);
});

test('slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime', { timeout: TEST_MS }, async () => {
  let delay = DELAY_MS;
  // In front of Keycloak, whose own answer comes late.
  const front = createServer((request, response) => {
    fetch(keycloak.baseUrl + request.url)
      .then(async (answer) => {
        const body = await answer.text();
        await sleep(delay);
        response.writeHead(answer.status, { 'Content-Type': 'application/json' }).end(body);
      })
      .catch(() => response.destroy());
  });
  await new Promise<void>((resolve) => front.listen(0, '127.0.0.1', resolve));
  cleanups.push(() => new Promise((resolve) => front.close(resolve).closeAllConnections()));
  const { port } = front.address() as AddressInfo;
  const limited = await startServiceForThisTest({
    NOTIFICATION_IDENTITY_FETCH_TIMEOUT_MS: SHORT_LIMIT_MS,
    WALLETPLATFORM_TENANTS_FILE: await tenantsFileWith(
      (tenant) => `http://127.0.0.1:${port}${new URL(tenant.issuerInternalUrl).pathname}`,
    ),
  });
  const token = await tokenOf(user);

  const start = performance.now();
  const answer = await list(token, '', { to: limited });
  const time = performance.now() - start;

  expect(answer).toMatchObject({ status: 503, code: 'DEPENDENCY_TIMEOUT' });
  expect(answer.headers['www-authenticate']).toBeUndefined(); // nobody said that the token is wrong
  expect(time).toBeLessThanOrEqual(ANSWER_WITHIN_MS);
  expect(time).toBeGreaterThan(Number(SHORT_LIMIT_MS) * 0.9);

  // The failure is not remembered: the first request after Keycloak is fast again gets through.
  delay = 0;
  expect(await list(token, '', { to: limited })).toMatchObject({ status: 200 });
});

test('missingKeycloakIsUpstreamUnavailable', { timeout: TEST_MS }, async () => {
  const nobody = `http://127.0.0.1:${await freePort()}`;
  const alone = await startServiceForThisTest({
    WALLETPLATFORM_TENANTS_FILE: await tenantsFileWith(() => nobody),
    // Windows tries a closed port again for about two seconds before it says so.
    NOTIFICATION_IDENTITY_FETCH_TIMEOUT_MS: '10000',
  });
  const token = await tokenOf(user);

  const answer = await list(token, '', { to: alone });

  expect(answer).toMatchObject({ status: 503, code: 'UPSTREAM_UNAVAILABLE' });
  expect(alone.logger.warnings.join()).toContain(`cannot load the keys of tenant ${user.tenantId}`);
  expect(alone.logger.warnings.join()).not.toContain(token);
  // Without the keys nobody gets in, and a token of an unknown issuer is still known to be wrong.
  expectUnauthenticated(
    await list(await keycloak.untrustedIssuerToken(), '', { to: alone }),
    'Bearer error="invalid_token"',
  );
});

test('responsesMatchOpenApi', { timeout: TEST_MS }, async () => {
  // `list` compares each answer of the other tests as well.
  await store(user);
  const token = await tokenOf(user);
  const answers = [await list(token), await list(token, '?limit=0'), await list(undefined)];
  expect(answers.map(({ status }) => status)).toEqual([200, 400, 401]);
  expect(answers.map(({ headers }) => headers['content-type'])).toEqual([
    'application/json; charset=utf-8',
    'application/problem+json',
    'application/problem+json',
  ]);
  for (const { headers } of answers) {
    expect(headers).not.toHaveProperty('x-powered-by');
    expect(headers).not.toHaveProperty('etag');
  }

  // The comparison itself finds a wrong answer.
  const [item] = (answers[0]!.body as { items: object[] }).items;
  const wrong = { items: [{ ...item, amount: '150000' }] };
  expect(violations(PATH, 200, 'application/json', wrong)).toEqual(['/items/0/amount must be integer']);
  expect(violations(PATH, 200, 'application/problem+json', answers[0]!.body)).toHaveLength(1);
  expect(violations(PATH, 418, 'application/problem+json', answers[1]!.body)).toHaveLength(1);
});

test('errorsAreLocalised_IT06', { timeout: TEST_MS }, async () => {
  const token = await tokenOf(user);
  const languages: [string | undefined, 'vi' | 'en'][] = [
    [undefined, 'vi'],
    ['vi', 'vi'],
    ['en', 'en'],
    ['en-US,en;q=0.9,vi;q=0.8', 'en'],
    ['fr', 'vi'],
  ];
  for (const [header, locale] of languages) {
    const headers: Record<string, string> = header === undefined ? {} : { 'Accept-Language': header };
    for (const [answer, code] of [
      [await list(token, '?limit=0', { headers }), 'INVALID_LIMIT'],
      [await list(undefined, '', { headers }), 'UNAUTHENTICATED'],
    ] as const) {
      const message = messageFor(code, locale);
      expect(answer.body).toEqual({
        type: 'about:blank',
        title: message,
        status: statusOf(code),
        detail: message,
        code,
      });
    }
  }
});

test('everyEmittedCodeIsInCatalog', { timeout: TEST_MS }, async () => {
  const headers = { Authorization: `Bearer ${await tokenOf(user)}` };
  const find = vi.spyOn(NotificationRepository.prototype, 'listForRecipient');
  cleanups.push(() => Promise.resolve(find.mockRestore()));
  // The type of ServiceError allows no code that is not in this list.
  for (const code of NOTIFICATION_ERROR_CODES) {
    find.mockRejectedValueOnce(new ServiceError(code));
    const answer = await send(PATH, { headers });
    const message = messageFor(code, 'vi');
    expect(answer.status, code).toBe(statusOf(code));
    expect(answer.body).toEqual({
      type: 'about:blank',
      title: message,
      status: statusOf(code),
      detail: message,
      code,
    });
  }
});

test.each(['/', '/v1', '/v1/none', `${PATH}/1`, `${PATH}/%zz`, '/%', '/health', '/health/other', '//', '/..'])(
  'unknownPathIsNotFound: %s',
  { timeout: TEST_MS },
  async (path) => {
    for (const method of ['GET', 'POST']) {
      const answer = await send(path, { method });
      expect(answer).toMatchObject({ status: 404, code: 'NOT_FOUND' });
      expect(answer.headers['content-type']).toBe('application/problem+json');
    }
  },
);

test.each([PATH, '/health/live', '/health/ready'])(
  'otherMethodIsNotAllowed: %s',
  { timeout: TEST_MS },
  async (path) => {
    for (const method of ['POST', 'PUT', 'PATCH', 'DELETE', 'OPTIONS']) {
      const answer = await send(path, { method });
      expect(answer, method).toMatchObject({ status: 405, code: 'METHOD_NOT_ALLOWED' });
      expect(answer.headers['allow']).toBe('GET, HEAD');
    }
  },
);

test('headNeedsATokenToo', { timeout: TEST_MS }, async () => {
  const Authorization = `Bearer ${await tokenOf(user)}`;
  expect(await send(PATH, { method: 'HEAD', headers: { Authorization } })).toMatchObject({ status: 200 });
  expect(await send(PATH, { method: 'HEAD' })).toMatchObject({ status: 401 });
});

test('unexpectedErrorTellsTheCallerNothing', { timeout: TEST_MS }, async () => {
  const broken = await startServiceForThisTest({});
  const secret = 'a detail of the inside';
  const find = vi.spyOn(NotificationRepository.prototype, 'listForRecipient').mockRejectedValue(new Error(secret));
  cleanups.push(() => Promise.resolve(find.mockRestore()));

  const answer = await list(await tokenOf(user), '', { to: broken });

  expect(answer).toMatchObject({ status: 500, code: 'INTERNAL_ERROR' });
  expect(JSON.stringify(answer.body)).not.toContain(secret);
  expect(broken.logger.errors.join()).toContain(secret);
});

test('missingTenantsFileStopsTheStart', { timeout: TEST_MS }, async () => {
  const missing = join(tmpdir(), crypto.randomUUID());
  await expect(startService({ WALLETPLATFORM_TENANTS_FILE: missing })).rejects.toThrow(missing);
});
