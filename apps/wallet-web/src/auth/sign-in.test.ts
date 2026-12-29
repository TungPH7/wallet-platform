import type { TenantConfig } from '@wallet-platform/platform-support';
import { afterAll, afterEach, beforeAll, beforeEach, expect, test, vi } from 'vitest';
import { fixtureTenants, type TestEnvironment, testEnvironment } from '../../test/environment';
import { FakeKeycloak } from '../../test/fake-keycloak';
import { request } from '../../test/next-request';
import { GET as callback } from '../app/auth/callback/route';
import { GET as login } from '../app/auth/login/route';
import { logout } from './logout';
import { getSession } from './session';

vi.mock('next/headers', () => import('../../test/next-request'));
vi.mock('next-intl/server', () => import('../../test/next-request'));

const SESSION_COOKIE = '__Host-Http-wallet-session';

let keycloak: FakeKeycloak;
let environment: TestEnvironment;
let tenant: TenantConfig;
let origin: string;

beforeAll(async () => {
  keycloak = await FakeKeycloak.start();
  tenant = keycloak.serve(fixtureTenants()[0]);
  environment = testEnvironment([tenant], keycloak.origin);
  origin = `http://${tenant.host}:${environment.variables.WALLET_WEB_PUBLIC_PORT}`;
});

afterAll(async () => {
  await keycloak.stop();
  environment.remove();
});

beforeEach(() => {
  for (const [name, value] of Object.entries(environment.variables)) vi.stubEnv(name, value);
  vi.spyOn(console, 'warn').mockReturnValue();
  Object.assign(request, { host: tenant.host, origin, locale: 'vi' });
  request.cookies.clear();
  Object.assign(keycloak, { delayMs: 0, signsWithAnotherKey: false, failsRevocation: false });
});

afterEach(() => {
  vi.unstubAllEnvs();
  vi.restoreAllMocks();
});

// The address that Next.js gives to a Route Handler is not the public one.
const get = (path: string): Request => new Request(`http://localhost${path}`, { headers: { Host: request.host } });

async function comeBack(change: (address: URL) => void = () => {}, returnTo = '/en'): Promise<string | null> {
  const answer = await login(get(`/auth/login?returnTo=${returnTo}`));
  const address = keycloak.signIn(answer.headers.get('Location') ?? '');
  change(address);
  return (await callback(get(address.pathname + address.search))).headers.get('Location');
}

test('aLoginOpensASessionAndReturnsToThePage', async () => {
  expect(await comeBack()).toBe(`${origin}/en`);

  expect(await getSession()).toMatchObject({
    tenantId: tenant.id,
    subject: 'some-user',
    displayName: 'Some User',
    accessToken: expect.stringMatching(/^access-/),
  });
  expect([...request.cookies.keys()]).toEqual([SESSION_COOKIE]);
});

test('everyLoginGivesTheSessionANewNameAndEndsTheOldOne', async () => {
  await comeBack();
  const old = request.cookies.get(SESSION_COOKIE)!;

  await comeBack();

  expect(await getSession()).not.toBeNull();
  request.cookies.set(SESSION_COOKIE, old);
  expect(await getSession()).toBeNull();
});

test.each<[string, string, (address: URL) => void]>([
  [
    'the user gives up',
    'UNAUTHENTICATED',
    ({ searchParams }) => {
      searchParams.delete('code');
      searchParams.set('error', 'access_denied');
    },
  ],
  ['the code is unknown', 'UNAUTHENTICATED', ({ searchParams }) => searchParams.set('code', 'guessed')],
  ['the state is another', 'UNAUTHENTICATED', ({ searchParams }) => searchParams.set('state', 'another')],
  [
    'another issuer answers',
    'UPSTREAM_UNAVAILABLE',
    ({ searchParams }) => searchParams.set('iss', 'http://issuer.invalid'),
  ],
  ['the issuer is not named', 'UPSTREAM_UNAVAILABLE', ({ searchParams }) => searchParams.delete('iss')],
])('noSessionWhen: %s', async (_, code, change) => {
  expect(await comeBack(change)).toBe(`${origin}/en/sign-in-failed?code=${code}`);
  expect(await getSession()).toBeNull();
});

test('anIdTokenThatKeycloakDidNotSignIsRefused', async () => {
  keycloak.signsWithAnotherKey = true;

  expect(await comeBack()).toBe(`${origin}/en/sign-in-failed?code=UPSTREAM_UNAVAILABLE`);
  expect(await getSession()).toBeNull();
});

test('aSlowKeycloakEndsTheLoginWithACodeWithinTheConfiguredTime', async () => {
  vi.stubEnv('WALLET_WEB_IDENTITY_TIMEOUT_MS', '300');
  keycloak.delayMs = 2000;
  const start = performance.now();

  expect(await comeBack(undefined, '/')).toBe(`${origin}/sign-in-failed?code=DEPENDENCY_TIMEOUT`);
  expect(performance.now() - start).toBeLessThan(1000);
});

test('theLimitCoversAllCallsOfALoginTogether', async () => {
  // Each of the two calls, for the tokens and for the keys, stays within the limit.
  vi.stubEnv('WALLET_WEB_IDENTITY_TIMEOUT_MS', '1000');
  keycloak.delayMs = 700;

  expect(await comeBack(undefined, '/')).toBe(`${origin}/sign-in-failed?code=DEPENDENCY_TIMEOUT`);
  expect(keycloak.keyRequests).toBeGreaterThan(0);
});

const openLogin = async (returnTo = '/en'): Promise<URL> => {
  const answer = await login(get(`/auth/login?returnTo=${encodeURIComponent(returnTo)}`));
  return keycloak.signIn(answer.headers.get('Location') ?? '');
};
const finish = async ({ pathname, search }: URL): Promise<string | null> =>
  (await callback(get(pathname + search))).headers.get('Location');

test('loginsInSeveralTabsDoNotDisturbEachOther', async () => {
  const older = await openLogin('/en/older');
  const newer = await openLogin('/en/newer');
  const guessed = new URL(older);
  guessed.searchParams.set('state', 'another');

  expect(await finish(guessed)).toBe(`${origin}/en/sign-in-failed?code=UNAUTHENTICATED`);
  expect(await finish(older)).toBe(`${origin}/en/older`);
  expect(await getSession()).not.toBeNull();
  expect(await finish(newer)).toBe(`${origin}/en/newer`);
  expect(await finish(newer), 'an answer is good for once').toBe(`${origin}/sign-in-failed?code=UNAUTHENTICATED`);
});

test('beyondFiveOpenLoginsTheOldestIsForgotten', async () => {
  // The longest page address that is kept, so that the cookie is as large as it can get.
  const page = `/en/${'x'.repeat(252)}`;
  const tabs = [];
  for (let tab = 0; tab < 6; tab += 1) tabs.push(await openLogin(page));

  expect(await finish(tabs[0]!)).toBe(`${origin}/en/sign-in-failed?code=UNAUTHENTICATED`);
  for (const tab of tabs.slice(1)) expect(await finish(tab)).toBe(origin + page);
  expect(await finish(await openLogin(`${page}x`)), 'a longer one becomes the home page').toBe(`${origin}/en`);
});

test('aLoginMayTakeAsLongAsConfigured', async () => {
  vi.useFakeTimers({ toFake: ['Date'] });
  try {
    vi.stubEnv('WALLET_WEB_SIGN_IN_TIMEOUT_MS', '600000');
    const inTime = await openLogin();
    const cookie = [...request.cookies.values()][0];
    expect(cookie?.options.maxAge).toBe(600);
    const late = await openLogin();
    vi.setSystemTime(Date.now() + 599_000);
    expect(await finish(inTime)).toBe(`${origin}/en`);
    // A login that is opened now renews the cookie, but not the older attempt in it.
    await openLogin();
    vi.setSystemTime(Date.now() + 2_000);
    expect(await finish(late)).toContain('code=UNAUTHENTICATED');
  } finally {
    vi.useRealTimers();
  }
});

test.each([
  ['server_error', 'UPSTREAM_UNAVAILABLE', 'Keycloak: UPSTREAM_UNAVAILABLE: error server_error'],
  ['temporarily_unavailable', 'UPSTREAM_UNAVAILABLE', 'Keycloak: UPSTREAM_UNAVAILABLE: error temporarily_unavailable'],
  ['invalid_scope', 'UPSTREAM_UNAVAILABLE', 'Keycloak: UPSTREAM_UNAVAILABLE: error invalid_scope'],
  [
    'call-this-number\nKeycloak: fine',
    'UPSTREAM_UNAVAILABLE',
    'Keycloak: UPSTREAM_UNAVAILABLE: error of an unknown kind',
  ],
])('anErrorOfKeycloakIsNotTheFaultOfTheUser: %j', async (error, code, line) => {
  const answer = await comeBack(({ searchParams }) => {
    searchParams.delete('code');
    searchParams.set('error', error);
    searchParams.set('error_description', 'text-of-the-caller');
  });

  expect(answer).toBe(`${origin}/en/sign-in-failed?code=${code}`);
  expect(vi.mocked(console.warn).mock.calls).toEqual([[line]]);
});

test('anUnknownHostHasNoLogin', async () => {
  request.host = 'unknown.localhost';

  expect((await login(get('/auth/login'))).status).toBe(404);
  expect((await callback(get('/auth/callback?code=x&state=x'))).status).toBe(404);
});

test('logoutEndsTheSessionHereAndAtKeycloak', async () => {
  await comeBack();
  const old = new Map(request.cookies);
  const before = keycloak.revocations.length;

  await expect(logout()).rejects.toMatchObject({ digest: expect.stringMatching(/;\/;/) });

  expect(keycloak.revocations).toHaveLength(before + 1);
  expect(keycloak.revocations.at(-1)?.get('token')).toBe(keycloak.issued.at(-2));
  expect(request.cookies.size).toBe(0);
  request.cookies = old;
  expect(await getSession()).toBeNull();
});

test.each([
  ['fails', { failsRevocation: true }, 'UPSTREAM_UNAVAILABLE'],
  ['does not answer', { delayMs: 2000 }, 'DEPENDENCY_TIMEOUT'],
])('theSessionHereEndsEvenWhenKeycloak: %s', async (_, trouble, code) => {
  await comeBack();
  const old = new Map(request.cookies);
  vi.stubEnv('WALLET_WEB_IDENTITY_TIMEOUT_MS', '300');
  Object.assign(keycloak, trouble);
  const start = performance.now();

  await expect(logout()).rejects.toMatchObject({ digest: expect.stringMatching(/;\/\?signOut=incomplete;/) });

  expect(performance.now() - start).toBeLessThan(1000);
  expect(console.warn).toHaveBeenCalledWith(expect.stringContaining(code));
  expect(request.cookies.size).toBe(0);
  request.cookies = old;
  expect(await getSession()).toBeNull();
});

test('logoutWithoutASessionGoesHome', async () => {
  request.locale = 'en';

  await expect(logout()).rejects.toMatchObject({ digest: expect.stringMatching(/;\/en;/) });
});

test('logoutFromAnotherOriginIsRefusedByTheActionItself', async () => {
  await comeBack();
  request.origin = 'http://evil.localhost';

  await expect(logout()).rejects.toMatchObject({ code: 'ORIGIN_NOT_ALLOWED' });
  expect(await getSession()).not.toBeNull();
});
