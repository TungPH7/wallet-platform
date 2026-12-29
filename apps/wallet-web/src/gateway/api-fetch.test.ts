import type { TenantConfig } from '@wallet-platform/platform-support';
import { afterAll, afterEach, beforeAll, beforeEach, expect, test, vi } from 'vitest';
import { fixtureTenants, type TestEnvironment, testEnvironment } from '../../test/environment';
import { FakeGateway } from '../../test/fake-gateway';
import { FakeKeycloak } from '../../test/fake-keycloak';
import { request } from '../../test/next-request';
import { getSession, openSession } from '../auth/session';
import { sessions } from '../auth/session-store';
import { apiFetch } from './api-fetch';

vi.mock('next/headers', () => import('../../test/next-request'));
vi.mock('next-intl/server', () => import('../../test/next-request'));

const IN_FIVE_MINUTES = 300_000;

let keycloak: FakeKeycloak;
let gateway: FakeGateway;
let environment: TestEnvironment;
let tenant: TenantConfig;

beforeAll(async () => {
  keycloak = await FakeKeycloak.start();
  gateway = await FakeGateway.start();
  const [first, second] = fixtureTenants();
  tenant = keycloak.serve(first);
  environment = testEnvironment([tenant, keycloak.serve(second)], gateway.origin);
});

afterAll(async () => {
  await gateway.stop();
  await keycloak.stop();
  environment.remove();
});

beforeEach(() => {
  for (const [name, value] of Object.entries(environment.variables)) vi.stubEnv(name, value);
  request.host = tenant.host;
  request.locale = 'vi';
  request.cookies.clear();
  gateway.requests.length = 0;
  gateway.delayMs = 0;
  gateway.answer = () => ({ status: 200, body: { answer: 'gateway' } });
  keycloak.tokenRequests.length = 0;
  keycloak.delayMs = 0;
  keycloak.refusesRefresh = false;
});

afterEach(() => {
  vi.unstubAllEnvs();
  vi.restoreAllMocks();
});

/** Signs a user in with an access token that lasts so long. */
const signedIn = (lifetimeMs: number): Promise<void> =>
  openSession({
    tenantId: tenant.id,
    subject: 'some-user',
    displayName: 'Some User',
    accessToken: 'first-access',
    expiresAt: Date.now() + lifetimeMs,
    refreshToken: 'first-refresh',
    endsAt: Date.now() + 1_800_000,
  });

async function timed<T>(work: Promise<T>): Promise<{ result: T; ms: number }> {
  const start = performance.now();
  return { result: await work, ms: performance.now() - start };
}

test('apiFetchCallsInternalGatewayWithTenantHost', async () => {
  await signedIn(IN_FIVE_MINUTES);

  const answer = await apiFetch('/api/v1/things?limit=2', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Host: 'other.example', Authorization: 'Bearer other' },
    body: '{"a":"ữ"}',
  });

  expect(answer.status).toBe(200);
  expect(await answer.json()).toEqual({ answer: 'gateway' });
  expect(gateway.requests).toHaveLength(1);
  expect(gateway.requests[0]).toMatchObject({
    method: 'POST',
    path: '/api/v1/things?limit=2',
    body: '{"a":"ữ"}',
    headers: { host: tenant.host, authorization: 'Bearer first-access', 'content-type': 'application/json' },
  });
});

test('apiFetchSendsAcceptLanguageOfActiveLocale', async () => {
  await signedIn(IN_FIVE_MINUTES);

  await apiFetch('/first');
  request.locale = 'en';
  await apiFetch('/second');

  expect(gateway.requests.map(({ headers }) => headers['accept-language'])).toEqual(['vi', 'en']);
});

test('apiFetchReachesNothingButTheGateway', async () => {
  await signedIn(IN_FIVE_MINUTES);

  for (const path of ['//evil.example/', 'https://evil.example/', '/\\evil.example/']) {
    await expect(apiFetch(path), path).rejects.toThrow(TypeError);
  }
});

test('slowGatewayReturnsUpstreamTimeoutWithinConfiguredTime', async () => {
  vi.spyOn(console, 'warn').mockReturnValue();
  vi.stubEnv('WALLET_WEB_GATEWAY_TIMEOUT_MS', '1000');
  await signedIn(IN_FIVE_MINUTES);
  gateway.delayMs = 3000;

  const { result, ms } = await timed(apiFetch('/slow'));

  expect(result.status).toBe(504);
  expect(await result.json()).toMatchObject({ code: 'UPSTREAM_TIMEOUT', status: 504 });
  expect(ms).toBeLessThanOrEqual(1500);
});

test('aGatewayThatIsGoneIsReportedAsUnavailable', async () => {
  vi.spyOn(console, 'warn').mockReturnValue();
  const gone = await FakeGateway.start();
  await gone.stop();
  vi.stubEnv('WALLET_WEB_GATEWAY_URL', gone.origin);
  await signedIn(IN_FIVE_MINUTES);

  const answer = await apiFetch('/any');

  expect(await answer.json()).toMatchObject({ code: 'UPSTREAM_UNAVAILABLE', status: 503 });
});

test('aCallWithoutAnAnswerLeavesOneLineInTheLog', async () => {
  const log = vi.spyOn(console, 'warn').mockReturnValue();
  await signedIn(IN_FIVE_MINUTES);
  const call = () =>
    apiFetch('/v1/transfers?secret=in-the-query', {
      method: 'POST',
      headers: { 'Idempotency-Key': 'some-key' },
      body: '{"note":"in-the-body"}',
    });

  gateway.answer = () => 'hang up';
  await call();
  vi.stubEnv('WALLET_WEB_GATEWAY_TIMEOUT_MS', '200');
  gateway.answer = () => ({ status: 200, body: {} });
  gateway.delayMs = 1000;
  await call();

  const lines = log.mock.calls.map((line) => line.join(' '));
  expect(lines).toEqual([
    expect.stringMatching(/^gateway: UPSTREAM_UNAVAILABLE \(ECONNRESET\): POST \/v1\/transfers after \d+ ms$/),
    expect.stringMatching(/^gateway: UPSTREAM_TIMEOUT: POST \/v1\/transfers after \d+ ms$/),
  ]);
  expect(Number(/(\d+) ms/.exec(lines[1]!)![1])).toBeGreaterThanOrEqual(190);
  // Not the token, a cookie, the query, a header, the body or the name of the host.
  expect(lines.join()).not.toMatch(new RegExp(`first-access|refresh|secret|some-key|in-the|${tenant.host}`));
});

test('anAnswerOfTheGatewayLeavesNoLine', async () => {
  const log = vi.spyOn(console, 'warn').mockReturnValue();
  await signedIn(IN_FIVE_MINUTES);
  gateway.answer = () => ({ status: 504, body: { code: 'UPSTREAM_TIMEOUT' } });

  expect((await apiFetch('/any')).status).toBe(504);

  expect(log).not.toHaveBeenCalled();
});

test('slowTokenRefreshEndsWithCodedErrorWithinConfiguredTime', async () => {
  vi.spyOn(console, 'warn').mockReturnValue();
  vi.stubEnv('WALLET_WEB_IDENTITY_TIMEOUT_MS', '1000');
  await signedIn(-1);
  keycloak.delayMs = 3000;

  const { result, ms } = await timed(apiFetch('/any'));

  expect(await result.json()).toMatchObject({ code: 'DEPENDENCY_TIMEOUT', status: 503 });
  expect(ms).toBeLessThanOrEqual(1500);
  expect(gateway.requests).toHaveLength(0);
  // Keycloak was slow, which says nothing about the session.
  expect(await getSession()).not.toBeNull();
});

test('expiredAccessTokenIsRefreshedOnce', async () => {
  await signedIn(-1);

  await Promise.all([apiFetch('/first'), apiFetch('/second')]);
  await apiFetch('/third');

  expect(keycloak.tokenRequests.map((form) => [form.get('grant_type'), form.get('refresh_token')])).toEqual([
    ['refresh_token', 'first-refresh'],
  ]);
  const tokens = new Set(gateway.requests.map(({ headers }) => headers.authorization));
  expect(gateway.requests).toHaveLength(3);
  expect(tokens.size).toBe(1);
  expect([...tokens][0]).toMatch(/^Bearer access-/);
  expect((await getSession())?.expiresAt).toBeGreaterThan(Date.now());
});

test('aTokenThatIsAboutToExpireIsRefreshedToo', async () => {
  await signedIn(5000);

  await apiFetch('/any');

  expect(keycloak.tokenRequests).toHaveLength(1);
});

test('refreshFailureEndsSessionAndRedirectsToLogin', async () => {
  request.locale = 'en';
  await signedIn(-1);
  keycloak.refusesRefresh = true;

  // redirect() of Next.js works by throwing an error that holds the address.
  await expect(apiFetch('/any')).rejects.toMatchObject({
    digest: expect.stringContaining('/auth/login?returnTo=%2Fen'),
  });

  expect(gateway.requests).toHaveLength(0);
  expect(await getSession()).toBeNull();
});

test('withoutASessionTheUserIsSentToTheLogin', async () => {
  await expect(apiFetch('/any')).rejects.toMatchObject({ digest: expect.stringContaining('/auth/login') });
  expect(gateway.requests).toHaveLength(0);
});

test('aSessionEndsAtItsTime', async () => {
  await signedIn(IN_FIVE_MINUTES);
  expect(await getSession()).toEqual({
    tenantId: tenant.id,
    subject: 'some-user',
    displayName: 'Some User',
    accessToken: 'first-access',
    expiresAt: expect.any(Number),
  });

  vi.spyOn(Date, 'now').mockReturnValue(Date.now() + 1_800_001);

  expect(await getSession()).toBeNull();
  sessions().create({ ...(await anyStoredSession()) });
  expect(sessions().size).toBe(1); // the ones that have ended are gone
});

const anyStoredSession = async () => ({
  tenantId: tenant.id,
  subject: 'x',
  displayName: 'x',
  accessToken: 'x',
  expiresAt: Date.now() + 1000,
  refreshToken: 'x',
  idToken: 'x',
  endsAt: Date.now() + 1000,
});
