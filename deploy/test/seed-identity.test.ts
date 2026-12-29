import { execFile, spawnSync } from 'node:child_process';
import { copyFileSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:http';
import type { AddressInfo } from 'node:net';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  KEYCLOAK_HOOK_TIMEOUT_MS,
  startTwoTenantKeycloak,
  type TwoTenantKeycloak,
} from '@wallet-platform/test-support';
import { afterAll, beforeAll, expect, test } from 'vitest';
import { parse } from 'yaml';
import { adminApi, adminPath } from './admin-api';

type User = { id: string; username: string; email: string; createdTimestamp: number };
type Client = {
  id: string;
  clientId: string;
  enabled: boolean;
  secret?: string;
  redirectUris: string[];
  attributes: Record<string, string>;
};
type SampleUser = { id: string; username: string; email: string };
type SampleData = { tenants: { tenantId: string; users: SampleUser[] }[] };
type Tenant = { id: string; issuer: string; audience: string };
type Result = { status: number | null; output: string };

const ROOT = fileURLToPath(new URL('../../', import.meta.url));
const SAMPLE_DATA_FILE = 'test-fixtures/two-tenants/sample-data.yaml';
const sampleData = parse(readFileSync(join(ROOT, SAMPLE_DATA_FILE), 'utf8')) as SampleData;

// Values of secrets are compared as booleans and by name, so that a failing test does not print one.
let keycloak: TwoTenantKeycloak;
let directory: string;
let secretsFile: string;
let secrets: Map<string, string>;
let firstRun: Result;

/** Git Bash takes a Windows path with forward slashes. */
const file = (name: string): string => join(directory, name).replaceAll('\\', '/');

function bash(args: string[], env: Record<string, string>): Result {
  const inherited = Object.fromEntries(Object.entries(process.env).filter(([name]) => !name.startsWith('SEED_')));
  const { status, stdout, stderr, error } = spawnSync('bash', args, {
    cwd: ROOT,
    env: { ...inherited, SEED_SAMPLE_DATA_FILE: SAMPLE_DATA_FILE, ...env },
    encoding: 'utf8',
  });
  if (error) throw error;
  return { status, output: stdout + stderr };
}

function seed(env: Record<string, string> = {}): Result {
  return bash(['scripts/seed-identity.sh', 'local'], {
    SEED_KEYCLOAK_URL: keycloak.baseUrl,
    SEED_SECRETS_FILE: secretsFile,
    SEED_TENANTS_FILE: keycloak.tenantsFile,
    ...env,
  });
}

const namesOfPrintedSecrets = (output: string): string[] =>
  [...secrets].filter(([, value]) => output.includes(value)).map(([name]) => name);

const usersOf = async (realm: string): Promise<User[]> =>
  (await adminApi(keycloak, adminPath(realm, 'users'))) as User[];
const sampleUsersOf = (tenant: string): SampleUser[] =>
  sampleData.tenants.find(({ tenantId }) => tenantId === tenant)?.users ?? [];

async function walletWebOf(realm: string): Promise<Client> {
  const [client] = (await adminApi(keycloak, `${realm}/clients?clientId=wallet-web`)) as Client[];
  if (client === undefined) throw new Error(`no wallet-web in ${realm}`);
  return client;
}

/** Logs in through the test client with the password that the secrets file holds under a name. */
function login(realm: string, username: string, passwordName: string): Promise<Response> {
  return fetch(`${keycloak.baseUrl}/realms/${realm}/protocol/openid-connect/token`, {
    method: 'POST',
    body: new URLSearchParams({
      grant_type: 'password',
      scope: 'openid',
      client_id: 'test-token',
      username,
      password: secrets.get(passwordName) ?? '',
    }),
  });
}

beforeAll(async () => {
  keycloak = await startTwoTenantKeycloak({ withUsers: false });
  directory = mkdtempSync(join(tmpdir(), 'wallet-platform-seed-'));
  secretsFile = file('secrets.env');
  writeFileSync(secretsFile, `KEYCLOAK_ADMIN_PASSWORD=${keycloak.adminPassword}\n`, { mode: 0o600 });
  const generated = bash(['-c', '. scripts/lib/secrets.sh && ensure_secrets "$1"', 'bash', secretsFile], {});
  expect(generated.status, generated.output).toBe(0);
  secrets = new Map(
    readFileSync(secretsFile, 'utf8')
      .split('\n')
      .filter((line) => /^[A-Z0-9_]+=/.test(line))
      .map((line) => [line.slice(0, line.indexOf('=')), line.slice(line.indexOf('=') + 1)]),
  );
  firstRun = seed();
}, KEYCLOAK_HOOK_TIMEOUT_MS);

afterAll(async () => {
  await keycloak?.stop();
  if (directory) rmSync(directory, { recursive: true, force: true });
}, KEYCLOAK_HOOK_TIMEOUT_MS);

test('firstRunSucceedsAndPrintsNoSecret', () => {
  expect(namesOfPrintedSecrets(firstRun.output)).toEqual([]);
  expect(firstRun.status, firstRun.output).toBe(0);
  for (const name of ['WALLET_WEB_CLIENT_SECRET', 'SAMPLE_PASSWORD_ALPHA_AN']) expect(firstRun.output).toContain(name);
});

test('realmsIsolateUsersWithTheSameEmail', async () => {
  const [alpha] = (await usersOf('alpha')).filter(({ username }) => username === 'an');
  const [beta] = (await usersOf('beta')).filter(({ username }) => username === 'an');
  expect(alpha?.email).toBeTruthy();
  expect(beta?.email).toBe(alpha?.email);
  expect(beta?.id).not.toBe(alpha?.id);

  const passwords = ['SAMPLE_PASSWORD_ALPHA_AN', 'SAMPLE_PASSWORD_BETA_AN'].map((name) => secrets.get(name));
  expect(passwords.every(Boolean), 'both passwords exist').toBe(true);
  expect(passwords[0] === passwords[1], 'the two passwords are the same').toBe(false);
  expect((await login('alpha', 'an', 'SAMPLE_PASSWORD_ALPHA_AN')).status).toBe(200);
  expect((await login('beta', 'an', 'SAMPLE_PASSWORD_BETA_AN')).status).toBe(200);
  const refused = await login('alpha', 'an', 'SAMPLE_PASSWORD_BETA_AN');
  expect(refused.ok).toBe(false);
  // The error for a wrong password, not for a request that is wrong in another way.
  expect(await refused.json()).toMatchObject({ error: 'invalid_grant', error_description: 'Invalid user credentials' });
});

test('sampleUsersComeFromSampleDataFile_IT01', async () => {
  const { walletplatform } = parse(readFileSync(keycloak.tenantsFile, 'utf8')) as {
    walletplatform: { tenants: Tenant[] };
  };
  const tenant = walletplatform.tenants.find(({ id }) => id === 'alpha');
  const user = sampleUsersOf('alpha').find(({ username }) => username === 'an');
  const answer = await login('alpha', 'an', 'SAMPLE_PASSWORD_ALPHA_AN');
  expect(answer.status).toBe(200);
  const { access_token: token } = (await answer.json()) as { access_token: string };
  const claims = JSON.parse(Buffer.from(token.split('.')[1] ?? '', 'base64url').toString('utf8')) as {
    iss: string;
    sub: string;
    aud: string | string[];
  };
  expect(claims.iss).toBe(tenant?.issuer);
  expect(claims.sub).toBe(user?.id);
  expect([claims.aud].flat()).toContain(tenant?.audience);

  for (const { tenantId, users } of sampleData.tenants) {
    const seeded = (await usersOf(tenantId)).map(({ id, username, email }) => ({ id, username, email }));
    const expected = users.map(({ id, username, email }) => ({ id, username, email }));
    expect(seeded, tenantId).toHaveLength(expected.length);
    expect(seeded, tenantId).toEqual(expect.arrayContaining(expected));
  }
});

test(
  'seedIdentityIsIdempotent',
  async () => {
    /** Everything the script could touch, with the times at which users and passwords were written. */
    const state = async (): Promise<unknown> =>
      Promise.all(
        sampleData.tenants.map(async ({ tenantId }) => {
          const { secret, ...client } = await walletWebOf(tenantId);
          const users = await usersOf(tenantId);
          const passwords = await Promise.all(
            users.map(async ({ id }) => {
              const all = (await adminApi(keycloak, adminPath(tenantId, 'users', id, 'credentials'))) as {
                createdDate: number;
              }[];
              return all.map(({ createdDate }) => createdDate);
            }),
          );
          const secretIsSeeded = secret === secrets.get('WALLET_WEB_CLIENT_SECRET');
          return { users, passwords, client, secretIsSeeded };
        }),
      );
    const before = await state();
    const second = seed();
    expect(namesOfPrintedSecrets(second.output)).toEqual([]);
    expect(second.status, second.output).toBe(0);
    expect(await state()).toEqual(before);
    expect(second.output).not.toMatch(/created|set the/);
  },
  KEYCLOAK_HOOK_TIMEOUT_MS,
);

test(
  'clientSecretAndRedirectComeFromInputs',
  async () => {
    const port = /^WALLET_WEB_PORT=(\d+)$/m.exec(readFileSync(join(ROOT, 'deploy/versions.env'), 'utf8'))?.[1];
    expect((await walletWebOf('alpha')).redirectUris).toEqual([`http://alpha.localhost:${port}/auth/callback`]);

    const run = seed({ SEED_PUBLIC_SCHEME: 'https', SEED_PUBLIC_PORT: '' });
    expect(run.status, run.output).toBe(0);
    const client = await walletWebOf('alpha');
    expect(client.redirectUris).toEqual(['https://alpha.localhost/auth/callback']);
    expect(client.attributes['post.logout.redirect.uris']).toBe('-');
    expect(client.secret === secrets.get('WALLET_WEB_CLIENT_SECRET'), 'the secret is the one in the file').toBe(true);

    const statusFor = async (redirectUri: string): Promise<number> => {
      const query = new URLSearchParams({
        client_id: 'wallet-web',
        redirect_uri: redirectUri,
        response_type: 'code',
        scope: 'openid',
        code_challenge: 'E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM', // the example of RFC 7636, appendix B
        code_challenge_method: 'S256',
      });
      const address = `${keycloak.baseUrl}/realms/alpha/protocol/openid-connect/auth?${query}`;
      return (await fetch(address, { redirect: 'manual' })).status;
    };
    expect(await statusFor('https://alpha.localhost/auth/callback')).toBe(200);
    for (const refused of [
      // Another path of the same origin.
      'https://alpha.localhost/',
      'https://alpha.localhost/callback',
      'https://alpha.localhost/auth/callback/more',
      'https://alpha.localhost/auth/callback?more=1',
      `http://alpha.localhost:${port}/auth/callback`,
      'http://alpha.localhost/auth/callback',
      'https://alpha.localhost.example.test/auth/callback',
      'https://alpha.localhost@example.test/auth/callback',
      'https://beta.localhost/auth/callback',
    ]) {
      expect(await statusFor(refused), refused).toBe(400);
    }
  },
  KEYCLOAK_HOOK_TIMEOUT_MS,
);

test(
  'noAddressIsAcceptedAfterLogoutEvenInARealmSeededBefore',
  async () => {
    const port = /^WALLET_WEB_PORT=(\d+)$/m.exec(readFileSync(join(ROOT, 'deploy/versions.env'), 'utf8'))?.[1];
    const home = `http://alpha.localhost:${port}/`;
    const statusFor = async (address: string): Promise<number> => {
      const query = new URLSearchParams({ client_id: 'wallet-web', post_logout_redirect_uri: address });
      const logout = `${keycloak.baseUrl}/realms/alpha/protocol/openid-connect/logout?${query}`;
      return (await fetch(logout, { redirect: 'manual' })).status;
    };
    // What the script registered before.
    const { id, attributes, ...client } = await walletWebOf('alpha');
    const old = { ...client, id, attributes: { ...attributes, 'post.logout.redirect.uris': home } };
    await adminApi(keycloak, adminPath('alpha', 'clients', id), { method: 'PUT', body: old });
    expect(await statusFor(home)).toBe(302);

    const run = seed();
    expect(run.status, run.output).toBe(0);
    const corrected = await walletWebOf('alpha');
    expect(corrected.attributes['post.logout.redirect.uris']).toBe('-');
    // The address after login too: Keycloak falls back to it when the attribute is empty.
    for (const refused of [home, ...corrected.redirectUris]) expect(await statusFor(refused), refused).toBe(400);

    const second = seed();
    expect(second.status, second.output).toBe(0);
    expect(second.output).not.toMatch(/set the/);
    expect(await walletWebOf('alpha')).toEqual(corrected);
  },
  KEYCLOAK_HOOK_TIMEOUT_MS,
);

test('disabledClientsStayDisabled', async () => {
  for (const { tenantId } of sampleData.tenants) {
    const clients = (await adminApi(keycloak, `${tenantId}/clients`)) as Client[];
    const disabled = clients.filter(({ enabled }) => !enabled).map(({ clientId }) => clientId);
    expect(disabled.sort(), tenantId).toEqual(['account', 'account-console', 'security-admin-console']);
  }
});

test('missingSecretStopsTheScript', () => {
  const incomplete = file('incomplete.env');
  const lines = readFileSync(secretsFile, 'utf8').split('\n');
  writeFileSync(incomplete, lines.filter((line) => !line.startsWith('SAMPLE_PASSWORD_ALPHA_BINH=')).join('\n'));
  // Nothing listens on port 1: the answer proves that the check comes before the first request.
  const { status, output } = seed({ SEED_SECRETS_FILE: incomplete, SEED_KEYCLOAK_URL: 'http://127.0.0.1:1' });
  expect(namesOfPrintedSecrets(output)).toEqual([]);
  expect(status).toBe(1);
  expect(output).toContain('SAMPLE_PASSWORD_ALPHA_BINH');
  expect(output).not.toContain('SAMPLE_PASSWORD_ALPHA_AN');
});

test(
  'badInputStopsTheScriptBeforeAnyChange',
  async () => {
    const [an, binh] = sampleUsersOf('alpha');
    if (an === undefined || binh === undefined) throw new Error('the fixture needs two users in alpha');
    const original = readFileSync(join(ROOT, SAMPLE_DATA_FILE), 'utf8');
    const tenants = readFileSync(keycloak.tenantsFile, 'utf8');
    const newId = '00000000-0000-4000-8000-000000000002';
    const newUser = (id: string, username: string, email: string): string =>
      original.replace(
        '    users:\n',
        `    users:\n      - { id: '${id}', username: '${username}', email: '${email}', displayName: Zed }\n`,
      );
    const before = (await usersOf('alpha')).map(({ id }) => id).sort();
    // The passwords exist, so that the bad value is the only reason to stop.
    const withPassword = file('zed.env');
    writeFileSync(withPassword, `${readFileSync(secretsFile, 'utf8')}SAMPLE_PASSWORD_ALPHA_ZED=unused-by-this-test\n`);

    const cases: [field: string, sampleData: string, tenants?: string][] = [
      ['tenants.0.users.0.id', newUser('../../master', 'zed', 'zed@wallet.test')],
      ['tenants.0.users.0.username', newUser(newId, 'zed x', 'zed@wallet.test')],
      ['tenants.0.users.0.email', newUser(newId, 'zed', 'zed@example.com')],
      [
        'tenants.0.users.0.displayName',
        newUser(newId, 'zed', 'zed@wallet.test').replace('displayName: Zed', "displayName: ' '"),
      ],
      ['two users with the same id', newUser(binh.id, 'zed', 'zed@wallet.test')],
      ['two users with the same email', newUser(newId, 'zed', binh.email)],
      ['two users with the same username', newUser(newId, 'binh', 'zed@wallet.test')],
      ['tenants.1.tenantId', original.replace('tenantId: beta', 'tenantId: ../beta')],
      ['walletplatform.tenants.0.host', original, tenants.replace('host: alpha.localhost', 'host: alpha.localhost/x')],
      ['walletplatform.tenants.1.id', original, tenants.replace('id: beta', 'id: beta/x')],
      [
        'walletplatform.tenants.0.webClientId',
        original,
        tenants.replace('webClientId: wallet-web', 'webClientId: a&b'),
      ],
    ];
    const badSampleData = file('bad-sample-data.yaml');
    const badTenants = file('bad-tenants.yaml');
    for (const [field, sampleText, tenantsText] of cases) {
      writeFileSync(badSampleData, sampleText);
      writeFileSync(badTenants, tenantsText ?? tenants);
      const { status, output } = seed({
        SEED_SECRETS_FILE: withPassword,
        SEED_SAMPLE_DATA_FILE: badSampleData,
        SEED_TENANTS_FILE: badTenants,
      });
      const after = (await usersOf('alpha')).map(({ id }) => id).sort();
      expect.soft(after, `users of alpha after a bad ${field}`).toEqual(before);
      expect.soft(status, field).toBe(1);
      expect.soft(output).toContain(field);
      expect.soft(output).toContain(tenantsText === undefined ? badSampleData : badTenants);
      expect.soft(output).not.toContain('created user');
    }
    const settings: Record<string, string>[] = [
      { SEED_PUBLIC_SCHEME: 'ftp' },
      { SEED_PUBLIC_PORT: '80/x' },
      { SEED_KEYCLOAK_URL: 'file:///x' },
      { SEED_HTTP_TIMEOUT_SECONDS: 'x' },
    ];
    for (const env of settings) {
      const { status, output } = seed(env);
      expect.soft(status, Object.keys(env)[0]).toBe(1);
      expect.soft(output).toContain(Object.keys(env)[0]);
    }
  },
  KEYCLOAK_HOOK_TIMEOUT_MS,
);

test(
  'adminPasswordNeverGoesToAProxy',
  async () => {
    // Throwaway values: if the script used the proxy, these would reach it and nothing else.
    const throwaway = file('throwaway.env');
    writeFileSync(
      throwaway,
      [...secrets.keys(), ''].map((name) => (name === '' ? '' : `${name}=throwaway`)).join('\n'),
    );
    const seen: string[] = [];
    const proxy = createServer((request, response) => {
      seen.push(`${request.method} ${request.url}`);
      response.writeHead(502).end();
    });
    proxy.on('connect', (request, socket) => {
      seen.push(`CONNECT ${request.url}`);
      socket.end('HTTP/1.1 502 Bad Gateway\r\n\r\n');
    });
    await new Promise<void>((resolve) => proxy.listen(0, '127.0.0.1', resolve));
    try {
      const address = `http://127.0.0.1:${(proxy.address() as AddressInfo).port}`;
      for (const [variable, target] of [
        ['http_proxy', 'http://127.0.0.1:1'],
        ['HTTPS_PROXY', 'https://127.0.0.1:1'],
        ['ALL_PROXY', 'http://127.0.0.1:1'],
      ] as const) {
        const inherited = Object.fromEntries(
          Object.entries(process.env).filter(([name]) => !/^SEED_|_proxy$/i.test(name)),
        );
        // Not spawnSync: the proxy runs in this process and has to be able to answer.
        const output = await new Promise<string>((resolve) => {
          const env = {
            ...inherited,
            [variable]: address,
            SEED_KEYCLOAK_URL: target,
            SEED_SECRETS_FILE: throwaway,
            SEED_TENANTS_FILE: keycloak.tenantsFile,
            SEED_SAMPLE_DATA_FILE: SAMPLE_DATA_FILE,
          };
          execFile('bash', ['scripts/seed-identity.sh', 'local'], { cwd: ROOT, env }, (error, _stdout, stderr) =>
            resolve(error === null ? 'the script succeeded' : stderr),
          );
        });
        // Nothing listens at the target; the message shows that the script got as far as sending the password.
        expect.soft(output).toContain('no answer from Keycloak');
        expect.soft(seen, variable).toEqual([]);
        seen.length = 0;
      }
    } finally {
      proxy.close();
    }
  },
  KEYCLOAK_HOOK_TIMEOUT_MS,
);

test(
  'userWithAnotherIdStopsTheScript',
  async () => {
    const [an] = sampleUsersOf('alpha');
    const otherId = '00000000-0000-4000-8000-000000000001';
    const changed = file('sample-data.yaml');
    copyFileSync(join(ROOT, SAMPLE_DATA_FILE), changed);
    writeFileSync(changed, readFileSync(changed, 'utf8').replace(an?.id ?? '', otherId));
    const { status, output } = seed({ SEED_SAMPLE_DATA_FILE: changed });
    expect(namesOfPrintedSecrets(output)).toEqual([]);
    expect(status).toBe(1);
    expect(output).toContain(otherId);
    expect((await usersOf('alpha')).map(({ id }) => id)).toContain(an?.id);
  },
  KEYCLOAK_HOOK_TIMEOUT_MS,
);
