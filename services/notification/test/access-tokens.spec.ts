import { createHmac } from 'node:crypto';
import { exportSPKI, importJWK, UnsecuredJWT } from 'jose';
import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import { AccessTokens, InvalidTokenError, KeysNotLoadedError } from '../src/auth/access-tokens.js';
import { FakeIssuer, newKey } from './fake-issuer.js';

// Most cases of TenantTokensTest in libs/java/platform-support. Decision 0031 says where the two sides differ.

const LIMIT_MS = 1000;
const SECOND = 1000;
const CACHE_MS = 300 * SECOND;
const REFRESH_INTERVAL_MS = 10 * SECOND;
const SKEW_SECONDS = 5;

let issuer: FakeIssuer;
let tokens: AccessTokens;

beforeEach(async () => {
  // Only the clock is replaced: the time limit of a call goes by the real one.
  vi.useFakeTimers({ toFake: ['Date'] });
  issuer = await FakeIssuer.start();
  tokens = new AccessTokens([issuer.first, issuer.second], LIMIT_MS);
});

afterEach(async () => {
  vi.useRealTimers();
  await issuer.stop();
});

const pass = (milliseconds: number): void => void vi.setSystemTime(Date.now() + milliseconds);
const inSeconds = (seconds: number): number => Math.floor(Date.now() / 1000) + seconds;

const expectRefused = (token: string) => expect(tokens.callerOf(token)).rejects.toBeInstanceOf(InvalidTokenError);

/** The token may be good; the service cannot tell. */
async function expectNotChecked(token: string, timedOut: boolean): Promise<void> {
  const error: unknown = await tokens.callerOf(token).catch((reason: unknown) => reason);
  expect(error).toBeInstanceOf(KeysNotLoadedError);
  expect((error as KeysNotLoadedError).timedOut).toBe(timedOut);
}

async function timeOf(action: () => Promise<unknown>): Promise<number> {
  const start = performance.now();
  await action();
  return performance.now() - start;
}

test('callerIsTheSubjectInTheTenantOfTheIssuer', async () => {
  for (const tenant of [issuer.first, issuer.second]) {
    expect(await tokens.callerOf(await issuer.token(tenant))).toEqual({ tenantId: tenant.id, subject: 'some-user' });
  }
  // The keys came from issuerInternalUrl; the address in `iss` does not exist.
  expect(issuer.calls).toEqual([FakeIssuer.keysPath(issuer.first), FakeIssuer.keysPath(issuer.second)]);
});

test.each<[string, () => Record<string, unknown>]>([
  ['no audience', () => ({ aud: undefined })],
  ['other audience', () => ({ aud: 'wallet' })],
  ['no end', () => ({ exp: undefined })],
  ['ended', () => ({ exp: inSeconds(-SKEW_SECONDS - 2) })],
  ['end that is no number', () => ({ exp: 'tomorrow' })],
  ['not valid yet', () => ({ nbf: inSeconds(SKEW_SECONDS + 60) })],
  ['no subject', () => ({ sub: undefined })],
  ['empty subject', () => ({ sub: '' })],
  ['blank subject', () => ({ sub: ' ' })],
  ['subject that is no text', () => ({ sub: 7 })],
  ['ID token', () => ({ typ: 'ID' })],
  ['refresh token', () => ({ typ: 'Refresh' })],
  ['no kind', () => ({ typ: undefined })],
  ['kind that is no text', () => ({ typ: ['Bearer'] })],
  ['bound to a key', () => ({ cnf: { jkt: 'x' } })],
  ['bound to a certificate', () => ({ cnf: { 'x5t#S256': 'x' } })],
])('tokenWithAWrongClaimIsRefused: %s', async (_, changes) => {
  await expectRefused(await issuer.token(issuer.first, changes()));
});

/** The header is made of text here, because the type of the library allows no `typ` that is not text. */
const tokenOfType = (typ: unknown): Promise<string> =>
  FakeIssuer.sign(issuer.keyOf(issuer.first), FakeIssuer.claims(issuer.first), { typ: typ as string });

test.each([undefined, null, '', ' ', 'JWT', 'jwt'])('headerTypeOfAJwtIsAccepted: %j', async (typ) => {
  expect(await tokens.callerOf(await tokenOfType(typ))).toBeDefined();
});

test.each(['at+jwt', 'logout+jwt', 'application/jwt', ' JWT ', 'anything', 7, {}])(
  'otherHeaderTypeIsRefused: %j',
  async (typ) => {
    await expectRefused(await tokenOfType(typ));
  },
);

test('refusalHoldsNothingOfTheToken', async () => {
  // Read before the signature is checked, so anyone can choose it.
  const crit = ['x\nforged line'];
  const [, claims, signature] = (await issuer.token(issuer.first)).split('.');
  const header = Buffer.from(JSON.stringify({ alg: 'RS256', crit })).toString('base64url');
  await expect(tokens.callerOf(`${header}.${claims}.${signature}`)).rejects.toThrow(/^ERR_JOSE_NOT_SUPPORTED$/);
});

test('clockSkewIsAllowedAfterTheEnd', async () => {
  const token = await issuer.token(issuer.first, { exp: inSeconds(-SKEW_SECONDS + 2) });
  expect(await tokens.callerOf(token)).toBeDefined();
});

test('unsignedTokenIsRefused', async () => {
  await expectRefused(new UnsecuredJWT(FakeIssuer.claims(issuer.first)).encode());
});

test('publicKeyIsNoSecret', async () => {
  // Everyone knows the public key, so nobody may use it as the secret of a signature.
  const key = issuer.keyOf(issuer.first);
  const publicKey = await importJWK({ ...key.publicJwk, ext: true }, 'RS256');
  const pem = await exportSPKI(publicKey as Parameters<typeof exportSPKI>[0]);
  const encode = (value: unknown): string => Buffer.from(JSON.stringify(value)).toString('base64url');
  const content = `${encode({ alg: 'HS256', kid: key.id })}.${encode(FakeIssuer.claims(issuer.first))}`;
  for (const secret of [pem, Buffer.from(pem.replace(/-----.*-----|\s/g, ''), 'base64')]) {
    await expectRefused(`${content}.${createHmac('sha256', secret).update(content).digest('base64url')}`);
  }
  expect(issuer.calls).toEqual([]);
});

test('otherAlgorithmIsRefusedWithoutAnyCall', async () => {
  const [header, claims, signature] = (await issuer.token(issuer.first)).split('.');
  const { kid } = JSON.parse(Buffer.from(header!, 'base64url').toString()) as { kid: string };
  const other = Buffer.from(JSON.stringify({ alg: 'RS512', kid })).toString('base64url');
  await expectRefused(`${other}.${claims}.${signature}`);
  expect(issuer.calls).toEqual([]);
});

test('changedClaimsBreakTheSignature', async () => {
  const [header, , signature] = (await issuer.token(issuer.first)).split('.');
  const [, claims] = (await issuer.token(issuer.first, { sub: 'other' })).split('.');
  await expectRefused(`${header}.${claims}.${signature}`);
});

test('keyOfAnotherTenantIsRefused', async () => {
  expect(await tokens.callerOf(await issuer.token(issuer.second))).toBeDefined();
  await expectRefused(await FakeIssuer.sign(issuer.keyOf(issuer.second), FakeIssuer.claims(issuer.first)));
});

test.each(['x', 'a.b', 'a.b.c', 'e30.e30.', '..', 'a.b.c.d.e'])('textThatIsNoTokenIsRefused: %s', async (token) => {
  await expectRefused(token);
  expect(issuer.calls).toEqual([]);
});

test('unknownIssuerIsRefusedWithoutAnyCall', async () => {
  const { issuer: name, issuerInternalUrl } = issuer.first;
  for (const iss of [undefined, '', issuer.origin, issuerInternalUrl, `${name}/`, name.toUpperCase(), [name], 7]) {
    await expectRefused(await issuer.token(issuer.first, { iss }));
  }
  expect(issuer.calls).toEqual([]);
});

test('addressInATokenIsNotCalled', async () => {
  const foreign = await newKey();
  const addresses = { jku: `${issuer.origin}/jku`, x5u: `${issuer.origin}/x5u`, jwk: foreign.publicJwk };
  await expectRefused(await FakeIssuer.sign(foreign, FakeIssuer.claims(issuer.first), addresses));
  expect(issuer.calls).toEqual([FakeIssuer.keysPath(issuer.first)]);
});

test('redirectOfTheKeysIsNotFollowed', async () => {
  issuer.handler = (_, response) => void response.writeHead(302, { Location: `${issuer.origin}/elsewhere` }).end();
  await expectNotChecked(await issuer.token(issuer.first), false);
  expect(issuer.calls).toEqual([FakeIssuer.keysPath(issuer.first)]);
});

test('keysAreLoadedOnceForTheCacheTime', async () => {
  await tokens.callerOf(await issuer.token(issuer.first));
  pass(CACHE_MS - SECOND);
  await tokens.callerOf(await issuer.token(issuer.first));
  expect(issuer.calls).toHaveLength(1);

  pass(2 * SECOND);
  await tokens.callerOf(await issuer.token(issuer.first));
  expect(issuer.calls).toHaveLength(2);
});

test('newKeyIsFoundWithoutWaitingForTheCacheToEnd', async () => {
  const old = await issuer.token(issuer.first);
  await tokens.callerOf(old);
  await issuer.rotate(issuer.first);
  pass(REFRESH_INTERVAL_MS + SECOND);

  expect(await tokens.callerOf(await issuer.token(issuer.first))).toBeDefined();
  expect(await tokens.callerOf(old)).toBeDefined();
  expect(issuer.calls).toHaveLength(2);
});

test('inventedKeysCauseOneCallInEachInterval', async () => {
  await tokens.callerOf(await issuer.token(issuer.first));
  const invented = await newKey();
  for (let interval = 1; interval <= 3; interval++) {
    for (let count = 0; count < 5; count++) {
      const claims = FakeIssuer.claims(issuer.first);
      await expectRefused(await FakeIssuer.sign(invented, claims, { kid: crypto.randomUUID() }));
    }
    expect(issuer.calls).toHaveLength(interval);
    pass(REFRESH_INTERVAL_MS + SECOND);
  }
});

test('loadedKeysOutliveKeycloakUntilTheCacheEnds', async () => {
  const token = await issuer.token(issuer.first, { exp: inSeconds(3600) });
  await tokens.callerOf(token);
  issuer.handler = (_, response) => void response.writeHead(500).end();

  pass(REFRESH_INTERVAL_MS + SECOND);
  expect(await tokens.callerOf(token)).toBeDefined();
  // Nobody can tell whether this key is new or invented.
  await expectNotChecked(await FakeIssuer.sign(await newKey(), FakeIssuer.claims(issuer.first)), false);
  expect(await tokens.callerOf(token)).toBeDefined();

  pass(CACHE_MS);
  await expectNotChecked(token, false);
});

test('failedLoadIsNotRemembered', async () => {
  const token = await issuer.token(issuer.first);
  issuer.handler = (_, response) => void response.writeHead(500).end();
  await expectNotChecked(token, false);

  issuer.handler = undefined;
  expect(await tokens.callerOf(token)).toBeDefined();
});

test.each([
  [404, '{"keys":[]}'],
  [200, '<html>'],
  [200, ''],
  [200, '{}'],
])('answerWithoutKeysIsUnavailable: %i %j', async (status, body) => {
  issuer.handler = (_, response) => void response.writeHead(status).end(body);
  await expectNotChecked(await issuer.token(issuer.first), false);
});

test('refusedConnectionIsUnavailable', { timeout: 15 * SECOND }, async () => {
  const token = await issuer.token(issuer.first);
  await issuer.stop();
  // Windows can try a closed port again for about two seconds before it says so.
  tokens = new AccessTokens([issuer.first], 10 * SECOND);
  await expectNotChecked(token, false);
});

test.each([false, true])('slowAnswerEndsAtTheLimit: starts in time %s', async (startsInTime) => {
  issuer.handler = (_, response) => {
    if (startsInTime) response.writeHead(200).write('{');
  };
  const token = await issuer.token(issuer.first);
  const time = await timeOf(() => expectNotChecked(token, true));
  expect(time).toBeGreaterThan(LIMIT_MS * 0.9);
  expect(time).toBeLessThan(LIMIT_MS * 2);
});

test('requestsThatWaitShareOneCallAndItsLimit', async () => {
  issuer.handler = () => undefined;
  const token = await issuer.token(issuer.first);
  const time = await timeOf(() => Promise.all(Array.from({ length: 20 }, () => expectNotChecked(token, true))));
  // One after another they would take twenty times the limit.
  expect(time).toBeLessThan(LIMIT_MS * 2);
  expect(issuer.calls).toEqual([FakeIssuer.keysPath(issuer.first)]);

  // The other tenant does not wait for it.
  issuer.handler = undefined;
  expect(await tokens.callerOf(await issuer.token(issuer.second))).toBeDefined();
});
