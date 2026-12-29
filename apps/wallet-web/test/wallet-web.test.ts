import { messageFor, type TenantConfig } from '@wallet-platform/platform-support';
import { afterAll, beforeAll, beforeEach, describe, expect, test } from 'vitest';
import en from '../src/i18n/messages/en.json';
import vi from '../src/i18n/messages/vi.json';
import { fixtureTenants, type TestEnvironment, testEnvironment } from './environment';
import { FakeGateway, type GatewayRequest, problem } from './fake-gateway';
import { FakeKeycloak } from './fake-keycloak';
import { type Answer, cookieHeader, runToExit, WebApp } from './web-app';

const HOOK_TIMEOUT_MS = 90_000;
const FOREIGN_ORIGIN = 'http://evil.localhost';

let keycloak: FakeKeycloak;
let gateway: FakeGateway;
let environment: TestEnvironment;
let app: WebApp;
let tenant: TenantConfig;
let other: TenantConfig;
let origin: string;
/** The Host header that a browser sends: with the port. */
let host: string;
let otherHost: string;

beforeAll(async () => {
  keycloak = await FakeKeycloak.start();
  gateway = await FakeGateway.start();
  const [first, second] = fixtureTenants();
  tenant = keycloak.serve({ ...first, displayName: 'Name From The File' });
  other = keycloak.serve(second);
  environment = testEnvironment([tenant, other], gateway.origin);
  host = `${tenant.host}:${environment.variables.WALLET_WEB_PUBLIC_PORT}`;
  otherHost = `${other.host}:${environment.variables.WALLET_WEB_PUBLIC_PORT}`;
  origin = `http://${host}`;
  app = await WebApp.start(environment.variables);
}, HOOK_TIMEOUT_MS);

afterAll(async () => {
  await app?.stop();
  await gateway?.stop();
  await keycloak?.stop();
  environment?.remove();
});

interface SignedIn {
  answer: Answer;
  cookies: string;
}

/** Goes through the login as a browser does. */
async function signIn(returnTo = '/', extraQuery = ''): Promise<SignedIn> {
  const login = await app.request(host, `/auth/login?returnTo=${encodeURIComponent(returnTo)}`);
  const callback = keycloak.signIn(login.location ?? '');
  const answer = await app.request(host, callback.pathname + callback.search + extraQuery, {
    headers: { Cookie: cookieHeader(login) },
  });
  return { answer, cookies: cookieHeader(login, answer) };
}

async function logoutAction(cookies: string, path = '/'): Promise<string> {
  const page = await app.request(host, path, { headers: { Cookie: cookies } });
  const id = /name="\$ACTION_ID_([0-9a-f]+)"/.exec(page.body)?.[1];
  expect(id, 'the page has a form with a Server Action').toBeDefined();
  return id!;
}

/** Sends the logout form of a page the way a browser without JavaScript does. */
async function submitLogout(cookies: string, headers: Record<string, string>, path = '/'): Promise<Answer> {
  const field = `$ACTION_ID_${await logoutAction(cookies, path)}`;
  const boundary = 'form-boundary';
  return app.request(host, path, {
    method: 'POST',
    headers: { Cookie: cookies, 'Content-Type': `multipart/form-data; boundary=${boundary}`, ...headers },
    body: `--${boundary}\r\nContent-Disposition: form-data; name="${field}"\r\n\r\n\r\n--${boundary}--\r\n`,
  });
}

/** Calls the logout the way the script of Next.js does. */
async function callLogout(cookies: string, headers: Record<string, string>, path = '/', to = path): Promise<Answer> {
  return app.request(host, to, {
    method: 'POST',
    headers: {
      Cookie: cookies,
      'Next-Action': await logoutAction(cookies, path),
      Accept: 'text/x-component',
      'Content-Type': 'text/plain;charset=UTF-8',
      ...headers,
    },
    body: '[]',
  });
}

/** No token, nor one of the parts of a JWT, is in what a browser has received. */
function expectNoToken(...answers: Answer[]): void {
  expect(keycloak.issued.length).toBeGreaterThan(0);
  const parts = keycloak.issued.flatMap((token) => [token, ...token.split('.')]);
  for (const { raw } of answers) for (const part of parts) expect(raw.includes(part), part).toBe(false);
}

describe('pages', () => {
  test('layoutShowsTestEnvironmentNotice_IT07', async () => {
    for (const [prefix, messages, language] of [
      ['', vi, 'vi'],
      ['/en', en, 'en'],
    ] as const) {
      for (const path of [prefix || '/', `${prefix}/sign-in-failed`]) {
        const { body } = await app.request(host, path);
        expect(body, path).toMatch(new RegExp(`<p class="notice"[^>]*>${messages.frame.testEnvironment}</p>`));
        expect(body, path).toContain(`<html lang="${language}"`);
      }
      // Next.js sends a not-found page as data that the browser renders, so there is no element to look for.
      const { body } = await app.request(host, `${prefix}/no-such-page`);
      expect(body).toContain(messages.frame.testEnvironment);
    }
  });

  test('vietnameseIsTheDefaultWhateverTheBrowserAsksFor', async () => {
    const answer = await app.request(host, '/', { headers: { 'Accept-Language': 'en-US,en;q=0.9' } });

    expect(answer.status).toBe(200);
    expect(answer.body).toContain(vi.home.signedOut);
  });

  test('everyPageLinksToItselfInTheOtherLanguage', async () => {
    for (const path of ['', '/sign-in-failed']) {
      const link = (body: string, name: string): string =>
        new RegExp(`<a[^>]*href="([^"]*)"[^>]*>${name}</a>`).exec(body)?.[1] ?? '';
      const vietnamese = await app.request(host, path || '/');
      expect(link(vietnamese.body, 'English')).toBe(`/en${path}`);
      // next-intl links to the default language with its prefix and takes the prefix away with a redirect.
      const english = await app.request(host, `/en${path}`);
      const back = await app.request(host, link(english.body, 'Tiếng Việt'));
      expect(new URL(back.location ?? '', origin).href).toBe(`${origin}${path || '/'}`);
    }
  });

  test('noSignUpRouteExists_IT08', async () => {
    for (const path of ['/signup', '/sign-up', '/register', '/dang-ky', '/en/signup', '/auth/register']) {
      expect((await app.request(host, path)).status, path).toBe(404);
    }
    for (const path of ['/', '/en', '/sign-in-failed']) {
      const { body } = await app.request(host, path);
      const links = [...body.matchAll(/<a\b[^>]*href="([^"]*)"[^>]*>(.*?)<\/a>/gs)].map(([, href, label]) => [
        href,
        label,
      ]);
      expect(links.length, path).toBeGreaterThan(0);
      expect(links.flat().join(' '), path).not.toMatch(/sign-?up|regist|đăng ký|dang-ky|create an account/i);
    }
  });

  test('tenantIsResolvedFromHost', async () => {
    expect((await app.request(host, '/')).body).toContain(tenant.displayName);
    expect((await app.request(otherHost, '/')).body).toContain(other.displayName);
    expect((await app.request(tenant.host.toUpperCase(), '/')).body).toContain(tenant.displayName);

    for (const [path, locale] of [
      ['/', 'vi'],
      ['/en', 'en'],
    ] as const) {
      const unknown = await app.request('unknown.localhost', path);
      expect(unknown.status).toBe(404);
      expect(unknown.body).toContain(messageFor('UNKNOWN_TENANT_HOST', locale));
      expect(unknown.body).not.toContain(tenant.displayName);
      expect(unknown.body).not.toContain(other.displayName);
    }
    expect((await app.request('unknown.localhost', '/auth/login')).status).toBe(404);
  });

  test('brandingComesFromTenantsFile', async () => {
    const { body } = await app.request(host, '/');

    expect(body).toMatch(/<title>Name From The File<\/title>/);
    expect(body).toMatch(/<header[^>]*>.*Name From The File.*<\/header>/s);
  });

  test('anUnknownPathIsNotFound', async () => {
    const answer = await app.request(host, '/no/such/page');

    expect(answer.status).toBe(404);
    expect(answer.body).toContain(messageFor('NOT_FOUND', 'vi'));
  });

  test('anAddressThatCannotBeDecodedIsNotFound', async () => {
    for (const path of ['/%', '/%E0%A4%A', '/en/%E0%A4%A', '/health/%E0%A4%A', '/_next/static/%E0%A4%A']) {
      const answer = await app.request(host, path);
      expect(answer.status, path).toBe(404);
      expect(JSON.parse(answer.body), path).toMatchObject({ code: 'NOT_FOUND' });
    }
  });

  test('healthEndpointsAnswerWithoutSessionOrTenantHost', async () => {
    for (const path of ['/health/live', '/health/ready']) {
      expect(await app.request('localhost', path), path).toMatchObject({ status: 200, location: undefined });
    }
  });
});

describe('login', () => {
  test('unauthenticatedVisitRedirectsToTenantRealm_IT02', async () => {
    const answer = await app.request(host, '/auth/login?returnTo=/en');
    const target = new URL(answer.location ?? '');

    expect(answer.status).toBe(303);
    expect(target.href.startsWith(`${tenant.issuer}/`)).toBe(true);
    expect(Object.fromEntries(target.searchParams)).toMatchObject({
      client_id: tenant.webClientId,
      response_type: 'code',
      code_challenge_method: 'S256',
      redirect_uri: `${origin}/auth/callback`,
      ui_locales: 'en',
    });
    // The edge refuses these three.
    for (const name of ['request', 'request_uri', 'response_mode']) expect(target.searchParams.has(name)).toBe(false);
  });

  test('sessionCookieIsHttpOnlySecureSameSiteLax', async () => {
    const { answer, cookies } = await signIn('/en');

    expect(answer).toMatchObject({ status: 303, location: `${origin}/en` });
    const cookie = answer.setCookies.find((value) => value.startsWith('__Host-Http-wallet-session='));
    const attributes = (cookie ?? '').toLowerCase().split('; ').slice(1); // they ignore letter case
    expect(attributes).toEqual(expect.arrayContaining(['httponly', 'secure', 'samesite=lax', 'path=/']));
    expect(attributes.join()).not.toContain('domain');
    // The login cookie is gone, and nothing the browser holds shows a token.
    expect(cookies.split('; ')).toHaveLength(1);
    expect(cookies).not.toMatch(/access-|refresh-/);
    expect((await app.request(host, '/', { headers: { Cookie: cookies } })).body).toContain('Some User');
  });

  test('theSessionOfOneTenantIsNoneOfAnother', async () => {
    const { cookies } = await signIn();

    const { body } = await app.request(otherHost, '/', { headers: { Cookie: cookies } });

    expect(body).toContain(vi.home.signedOut);
    expect(body).not.toContain('Some User');
  });

  test('theReturnAddressStaysOnThisOrigin', async () => {
    for (const address of ['https://evil.example/', '//evil.example/', '/\\evil.example', 'javascript:alert(1)']) {
      expect((await signIn(address)).answer.location, address).toBe(`${origin}/`);
    }
  });

  test('aCallbackThatThisBrowserDidNotStartIsRefused', async () => {
    const login = await app.request(host, '/auth/login?returnTo=/en');
    const callback = keycloak.signIn(login.location ?? '');
    const before = keycloak.tokenRequests.length;

    const withoutCookie = await app.request(host, callback.pathname + callback.search);
    callback.searchParams.set('state', 'another');
    const otherState = await app.request(host, callback.pathname + callback.search, {
      headers: { Cookie: cookieHeader(login) },
    });

    expect(withoutCookie.location).toBe(`${origin}/sign-in-failed?code=UNAUTHENTICATED`);
    expect(otherState.location).toBe(`${origin}/en/sign-in-failed?code=UNAUTHENTICATED`);
    expect(cookieHeader(withoutCookie, otherState)).toBe('');
    expect(keycloak.tokenRequests).toHaveLength(before);
  });

  test('theFailurePageShowsOnlyTextsOfTheCatalog', async () => {
    const known = await app.request(host, '/en/sign-in-failed?code=DEPENDENCY_TIMEOUT');
    const unknown = await app.request(host, '/en/sign-in-failed?code=Call-this-number');

    expect(known.body).toContain(messageFor('DEPENDENCY_TIMEOUT', 'en'));
    expect(unknown.status).toBe(200);
    expect(unknown.body).toContain(messageFor('UNAUTHENTICATED', 'en'));
  });
});

describe('requests that change state', () => {
  test('crossOriginPostIsRejected', async () => {
    const { cookies } = await signIn();
    gateway.requests.length = 0;

    for (const headers of [{ Origin: FOREIGN_ORIGIN }, { Origin: 'null' }, { Origin: `http://${tenant.host}` }, {}]) {
      const refused = await submitLogout(cookies, headers as Record<string, string>);
      expect(refused.status, JSON.stringify(headers)).toBe(403);
      expect(refused.contentType).toContain('application/problem+json');
      expect(JSON.parse(refused.body)).toMatchObject({ code: 'ORIGIN_NOT_ALLOWED', status: 403 });
    }
    expect(gateway.requests).toHaveLength(0);
    // The session is still there: no refused request has ended it.
    expect((await app.request(host, '/', { headers: { Cookie: cookies } })).body).toContain('Some User');

    expect((await submitLogout(cookies, { Origin: origin })).status).toBe(303);
  });

  test('noAddressHidesAServerActionFromTheOriginCheck', async () => {
    const { cookies } = await signIn();

    for (const to of ['/_next/static/x', '/_next/image', '/health/live', '/auth/login', '/auth/callback']) {
      const refused = await callLogout(cookies, { Origin: FOREIGN_ORIGIN }, '/', to);
      expect(refused.status, to).toBe(403);
      expect(JSON.parse(refused.body), to).toMatchObject({ code: 'ORIGIN_NOT_ALLOWED' });
    }
    expect((await app.request(host, '/', { headers: { Cookie: cookies } })).body).toContain('Some User');
  });

  test.each([
    ['without JavaScript', submitLogout],
    ['with JavaScript', callLogout],
  ])('logoutEndsSessionHereAndAtKeycloak %s', async (_, leave) => {
    const { answer: login, cookies } = await signIn('/en');
    const signedIn = await app.request(host, '/en', { headers: { Cookie: cookies } });
    keycloak.revocations.length = 0;

    const answer = await leave(cookies, { Origin: origin }, '/en');

    // The server ends the session with the token that it holds itself, as the client that the token belongs to.
    expect(keycloak.revocations).toHaveLength(1);
    expect(Object.fromEntries(keycloak.revocations[0]!)).toMatchObject({
      token: keycloak.issued.at(-2),
      token_type_hint: 'refresh_token',
      client_id: tenant.webClientId,
    });
    expect(answer.location ?? /x-action-redirect\n(.*?);/i.exec(answer.raw)?.[1]).toBe('/en');
    expect(answer.setCookies.join()).toMatch(/__Host-Http-wallet-session=;.*Max-Age=0/i);
    expect(answer.body).not.toContain(messageFor('UNKNOWN_TENANT_HOST', 'en'));
    // A copy of the old cookie opens nothing.
    const after = await app.request(host, '/en', { headers: { Cookie: cookies } });
    expect(after.body).toContain(en.home.signedOut);
    expectNoToken(login, signedIn, answer, after);
  });
});

/** The fields of the transfer form that a page shows, hidden ones included, with their values. */
function transferFields(html: string): Map<string, string> {
  const form = /<main>.*?(<form.*?<\/form>)/s.exec(html)?.[1] ?? '';
  const fields = new Map<string, string>();
  for (const [input] of form.matchAll(/<input[^>]*>/g)) {
    const attribute = (name: string): string =>
      (new RegExp(` ${name.replace('$', '\\$')}="([^"]*)"`).exec(input)?.[1] ?? '')
        .replaceAll('&quot;', '"')
        .replaceAll('&amp;', '&');
    fields.set(attribute('name'), attribute('value'));
  }
  return fields;
}

const spaces = (html: string): string => html.replaceAll(/[\u00a0\u202f]/g, ' ');

describe('wallet, transfer and notifications', () => {
  const RECIPIENT = '0123456789';
  let balances: Map<string | undefined, number>;

  /** A ledger with a balance for each access token, and one transfer for each key. */
  function ledger({ method, path, headers, body }: GatewayRequest) {
    const balance = balances.get(headers.authorization) ?? 1_000_000;
    if (path === '/v1/notifications') {
      const received = { id: 'n', type: 'TRANSFER_RECEIVED', currency: 'VND', fromWalletNumber: RECIPIENT };
      return { status: 200, body: { items: [{ ...received, amount: balance, createdAt: '2026-12-29T03:04:05Z' }] } };
    }
    if (method === 'GET') return { status: 200, body: { walletNumber: '0987654321', currency: 'VND', balance } };
    const order = JSON.parse(body) as { amount: number };
    const key = String(headers['idempotency-key']);
    const replayed = balances.has(key);
    if (!replayed) balances.set(headers.authorization, balance - order.amount).set(key, 0);
    const transfer = { ...order, transferId: key, fromWalletNumber: '0987654321', createdAt: '2026-12-29T03:04:05Z' };
    return { status: replayed ? 200 : 201, body: transfer };
  }

  beforeEach(() => {
    balances = new Map();
    gateway.answer = ledger;
    gateway.requests.length = 0;
  });

  const open = (path: string, cookies: string, at = host): Promise<Answer> =>
    app.request(at, path, { headers: { Cookie: cookies } });

  /** Sends the form the way a browser without JavaScript does. */
  function submit(cookies: string, fields: Map<string, string>, headers = { Origin: origin }, path = '/transfer') {
    const boundary = 'form-boundary';
    const parts = [...fields].map(
      ([name, value]) => `--${boundary}\r\nContent-Disposition: form-data; name="${name}"\r\n\r\n${value}\r\n`,
    );
    return app.request(host, path, {
      method: 'POST',
      headers: { Cookie: cookies, 'Content-Type': `multipart/form-data; boundary=${boundary}`, ...headers },
      body: `${parts.join('')}--${boundary}--\r\n`,
    });
  }

  const filled = async (cookies: string, amount = '150000', path = '/transfer'): Promise<Map<string, string>> =>
    transferFields((await open(path, cookies)).body)
      .set('toWalletNumber', RECIPIENT)
      .set('amount', amount);

  const transfers = (): GatewayRequest[] => gateway.requests.filter(({ method }) => method === 'POST');

  test('transferFormShowsNewBalanceAfterSuccess_IT04', async () => {
    const { cookies } = await signIn();
    for (const [prefix, before, after, amount] of [
      ['', '1.000.000 ₫', '850.000 ₫', '150.000 ₫'],
      ['/en', '₫850,000', '₫700,000', '₫150,000'],
    ] as const) {
      expect(spaces((await open(`${prefix}/wallet`, cookies)).body)).toContain(before);

      const answer = await submit(
        cookies,
        await filled(cookies, '150000', `${prefix}/transfer`),
        undefined,
        `${prefix}/transfer`,
      );

      expect(answer.status).toBe(303);
      expect(answer.location).toMatch(new RegExp(`^${prefix}/wallet\\?transfer=`));
      const page = await open(answer.location!, cookies);
      expect(spaces(page.body)).toContain(after);
      const receipt = /<p[^>]*role="status"[^>]*>(.*?)<\/p>/s.exec(spaces(page.body))?.[1];
      expect(receipt).toContain(amount);
      expect(receipt).toContain(RECIPIENT);
      expectNoToken(answer, page);

      // Reading the page again, as after a reload or a step back, sends nothing.
      const sent = transfers().length;
      await open(answer.location!, cookies);
      await open(`${prefix}/transfer`, cookies);
      expect(transfers()).toHaveLength(sent);
    }
  });

  test('transferFormCreatesOneIdempotencyKeyPerSubmission_IT15', async () => {
    const { cookies } = await signIn();
    const fields = await filled(cookies);
    const key = fields.get('idempotencyKey');
    expect(key).toMatch(/^[A-Za-z0-9_-]{16,64}$/);

    const answers = await Promise.all([submit(cookies, fields), submit(cookies, fields)]);

    expect(answers.map(({ status }) => status)).toEqual([303, 303]);
    expect(transfers().map(({ headers }) => headers['idempotency-key'])).toEqual([key, key]);
    expect(spaces((await open('/wallet', cookies)).body)).toContain('850.000 ₫');
    expect((await filled(cookies)).get('idempotencyKey')).not.toBe(key);
  });

  test('aFormThatComesBackKeepsItsKeyAndFields_IT16', async () => {
    const { cookies } = await signIn();
    const fields = await filled(cookies);
    const outage = (request: GatewayRequest) => (request.method === 'POST' ? ('hang up' as const) : ledger(request));
    gateway.answer = outage;

    const answer = await submit(cookies, fields.set('note', 'Cà phê'));
    const again = transferFields(answer.body);

    expect(answer.body).toContain(vi.transfer.unresolved);
    for (const name of ['idempotencyKey', 'toWalletNumber', 'amount', 'note']) {
      expect(again.get(name), name).toBe(fields.get(name));
    }
    // Another recipient, whom the ledger refuses while the first attempt can still be at work.
    gateway.answer = (request) => (request.method === 'POST' ? problem(404, 'WALLET_NOT_FOUND') : ledger(request));
    const refused = await submit(cookies, new Map(again).set('toWalletNumber', '9999999999'));
    const open = transferFields(refused.body);
    expect(refused.body).toContain(vi.transfer.unresolvedEarlier);
    expect(open.get('unresolved')).toBe('true');
    expect(open.get('idempotencyKey')).toBe(fields.get('idempotencyKey'));

    gateway.answer = ledger;
    expect((await submit(cookies, open.set('toWalletNumber', RECIPIENT))).status).toBe(303);
    expect(new Set(transfers().map(({ headers }) => headers['idempotency-key'])).size).toBe(1);
  });

  test('aTransferFromAForeignOriginIsForbidden', async () => {
    const { cookies } = await signIn();
    const refused = await submit(cookies, await filled(cookies), { Origin: FOREIGN_ORIGIN });

    expect(refused.status).toBe(403);
    expect(JSON.parse(refused.body)).toMatchObject({ code: 'ORIGIN_NOT_ALLOWED' });
    expect(transfers()).toHaveLength(0);
  });

  test('pagesAreNotCachedAcrossUsers', async () => {
    const first = await signIn();
    const firstToken = `Bearer ${keycloak.issued.at(-3)}`;
    const second = await signIn();
    const secondToken = `Bearer ${keycloak.issued.at(-3)}`;
    expect(secondToken).not.toBe(firstToken);
    balances.set(firstToken, 111_111).set(secondToken, 222_222);

    for (const path of ['/wallet', '/transfer', '/notifications']) {
      for (const [cookies, own, foreign] of [
        [first.cookies, '111.111 ₫', '222.222 ₫'],
        [second.cookies, '222.222 ₫', '111.111 ₫'],
        [first.cookies, '111.111 ₫', '222.222 ₫'],
      ] as const) {
        const answer = await open(path, cookies);
        expect(spaces(answer.body), path).toContain(own);
        expect(spaces(answer.body), path).not.toContain(foreign);
        // No cache on the way keeps it either.
        expect(answer.raw, path).toMatch(/cache-control\n[^\n]*no-store/i);
        expectNoToken(answer);
      }
      const { status, location } = await open(path, '');
      expect(status, path).toBe(307);
      expect(location, path).toContain('/auth/login');
      expect((await open(path, first.cookies, otherHost)).location, path).toContain('/auth/login');
    }
  });

  test('onlyASignedInUserSeesTheLinksToThePages', async () => {
    const { cookies } = await signIn();
    const signedIn = (await open('/en', cookies)).body;
    const signedOut = (await open('/en', '')).body;
    for (const path of ['/en/wallet', '/en/transfer', '/en/notifications']) {
      expect(signedIn).toContain(`href="${path}"`);
      expect(signedOut).not.toContain(`href="${path}"`);
    }
  });
});

describe('start', () => {
  test('missingSecretsStopStartup', async () => {
    const { WALLET_WEB_CLIENT_SECRET, WALLET_WEB_SESSION_SECRET, ...rest } = environment.variables;

    const withoutClientSecret = await runToExit({ ...rest, WALLET_WEB_SESSION_SECRET: WALLET_WEB_SESSION_SECRET! });
    const withoutSessionSecret = await runToExit({ ...rest, WALLET_WEB_CLIENT_SECRET: WALLET_WEB_CLIENT_SECRET! });

    expect(withoutClientSecret.exitCode).toBe(1);
    expect(withoutClientSecret.output).toContain('WALLET_WEB_CLIENT_SECRET is not set');
    expect(withoutClientSecret.output).not.toContain(WALLET_WEB_SESSION_SECRET);
    expect(withoutSessionSecret.exitCode).toBe(1);
    expect(withoutSessionSecret.output).toContain('WALLET_WEB_SESSION_SECRET is not set');
    expect(withoutSessionSecret.output).not.toContain(WALLET_WEB_CLIENT_SECRET);
  }, 130_000);
});
