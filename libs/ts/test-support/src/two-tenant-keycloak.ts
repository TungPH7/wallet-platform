import { randomBytes } from 'node:crypto';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { GenericContainer, Wait } from 'testcontainers';
import { parse, stringify } from 'yaml';
import { containerImage } from './container-image';
import { requireDocker } from './docker';
import { recordOutput, startFailure } from './start-failure';
import { repositoryPath } from './repository';
import { KEYCLOAK_START_TIMEOUT_MS } from './settings';

export type TokenVariant = 'valid' | 'expired' | 'no-audience';

export interface TwoTenantKeycloak {
  /** Address of Keycloak as seen from the test process, without a trailing slash. */
  baseUrl: string;
  /** Password of the user `admin` in the realm `master`. */
  adminPassword: string;
  /** Path of a tenants file whose issuer addresses point at this container. */
  tenantsFile: string;
  /** An access token of a sample user. Needs `withUsers: true`. */
  tokenFor(tenantId: string, username: string, variant?: TokenVariant): Promise<string>;
  /** A token that is fine except that its issuer is no tenant. */
  untrustedIssuerToken(): Promise<string>;
  stop(): Promise<void>;
}

interface UserRepresentation {
  id: string;
  username: string;
  enabled: boolean;
  email: string;
  emailVerified: boolean;
  firstName: string;
  credentials?: { type: 'password'; value: string; temporary: false }[];
}

interface RealmRepresentation {
  realm: string;
  clients: unknown[];
  users?: UserRepresentation[];
}

interface SampleData {
  tenants: { tenantId: string; users: { id: string; username: string; email: string; displayName: string }[] }[];
}

interface ComposeFile {
  services: { keycloak: { environment: { KC_FEATURES_DISABLED: string } } };
}

interface TenantsFile {
  walletplatform: { tenants: { id: string; issuer: string; issuerInternalUrl: string }[] };
}

const COMPOSE_FILE = 'deploy/compose/infra.yaml';
const FIXTURES = 'test-fixtures/two-tenants';
const THEME = 'wallet-platform';
const HTTP_PORT = 8080;
const MANAGEMENT_PORT = 9000;
const MEMORY_LIMIT_GB = 1; // the limit of Keycloak in COMPOSE_FILE

const CLIENT_OF_VARIANT: Record<TokenVariant, string> = {
  valid: 'test-token',
  expired: 'test-token-short-lived',
  'no-audience': 'test-token-no-audience',
};

const read = (path: string): Promise<string> => readFile(repositoryPath(path), 'utf8');
const readJson = async <T>(path: string): Promise<T> => JSON.parse(await read(path)) as T;
const readYaml = async <T>(path: string): Promise<T> => parse(await read(path)) as T;
const randomPassword = (): string => randomBytes(24).toString('base64url');
const passwordKey = (realm: string, username: string): string => `${realm}/${username}`;

/**
 * Starts Keycloak in a container with the realms of deploy/keycloak/realms/ (one for each tenant), the realm
 * `untrusted` and the token clients of test-fixtures/two-tenants/. Every password is random and lives in
 * this process only. Give the hook that calls this KEYCLOAK_HOOK_TIMEOUT_MS.
 */
export async function startTwoTenantKeycloak(options: { withUsers: boolean }): Promise<TwoTenantKeycloak> {
  await requireDocker();
  // Testcontainers starts a helper container (Ryuk) that removes the containers of this run when the
  // process ends without stopping them. Its image is pinned with the others.
  process.env.RYUK_CONTAINER_IMAGE = containerImage('RYUK_IMAGE');

  const passwords = new Map<string, string>();
  const withPassword = (realm: string, user: UserRepresentation): UserRepresentation => {
    const value = randomPassword();
    passwords.set(passwordKey(realm, user.username), value);
    return { ...user, credentials: [{ type: 'password', value, temporary: false }] };
  };

  const tenants = await readYaml<TenantsFile>(`${FIXTURES}/tenants.yaml`);
  const sampleData = await readYaml<SampleData>(`${FIXTURES}/sample-data.yaml`);
  const slice = await readYaml<ComposeFile>(COMPOSE_FILE);
  const tokenClients = await readJson<unknown[]>(`${FIXTURES}/test-token-clients.json`);

  const realms = await Promise.all(
    tenants.walletplatform.tenants.map(async ({ id }) => {
      const realm = await readJson<RealmRepresentation>(`deploy/keycloak/realms/${id}-realm.json`);
      realm.clients.push(...tokenClients);
      if (options.withUsers) {
        const users = sampleData.tenants.find(({ tenantId }) => tenantId === id)?.users ?? [];
        realm.users = users.map(({ id: userId, username, email, displayName }) =>
          withPassword(id, {
            id: userId,
            username,
            enabled: true,
            email,
            emailVerified: true,
            firstName: displayName,
          }),
        );
      }
      return realm;
    }),
  );
  const untrusted = await readJson<RealmRepresentation>(`${FIXTURES}/untrusted-realm.json`);
  untrusted.users = (untrusted.users ?? []).map((user) => withPassword(untrusted.realm, user));

  const adminPassword = randomPassword();
  const output = recordOutput();
  const container = await new GenericContainer(containerImage('KEYCLOAK_IMAGE'))
    .withCommand(['start-dev', '--import-realm'])
    .withEnvironment({
      KC_BOOTSTRAP_ADMIN_USERNAME: 'admin',
      KC_BOOTSTRAP_ADMIN_PASSWORD: adminPassword,
      KC_HEALTH_ENABLED: 'true',
      KC_FEATURES_DISABLED: slice.services.keycloak.environment.KC_FEATURES_DISABLED,
    })
    .withCopyContentToContainer(
      [...realms, untrusted].map((realm) => ({
        content: JSON.stringify(realm),
        target: `/opt/keycloak/data/import/${realm.realm}-realm.json`,
        mode: 0o644,
      })),
    )
    .withCopyDirectoriesToContainer([
      { source: repositoryPath(`deploy/keycloak/themes/${THEME}`), target: `/opt/keycloak/themes/${THEME}` },
    ])
    .withResourcesQuota({ memory: MEMORY_LIMIT_GB })
    .withExposedPorts(HTTP_PORT, MANAGEMENT_PORT)
    // Ready only after the realms are imported (https://www.keycloak.org/server/importExport).
    .withWaitStrategy(Wait.forHttp('/health/ready', MANAGEMENT_PORT, { abortOnContainerExit: true }))
    .withStartupTimeout(KEYCLOAK_START_TIMEOUT_MS)
    .withLogConsumer(output.consume)
    .start()
    .catch((cause: unknown) => {
      throw startFailure('Keycloak', cause, output.lines(), [adminPassword, ...passwords.values()]);
    });
  const baseUrl = `http://${container.getHost()}:${container.getMappedPort(HTTP_PORT)}`;

  const atThisContainer = (url: string): string => baseUrl + new URL(url).pathname;
  for (const tenant of tenants.walletplatform.tenants) {
    tenant.issuer = atThisContainer(tenant.issuer);
    tenant.issuerInternalUrl = atThisContainer(tenant.issuerInternalUrl);
  }
  const directory = await mkdtemp(join(tmpdir(), 'wallet-platform-tenants-'));
  const tenantsFile = join(directory, 'tenants.yaml');
  await writeFile(tenantsFile, stringify(tenants));

  async function accessToken(realm: string, username: string, clientId: string): Promise<string> {
    const password = passwords.get(passwordKey(realm, username));
    if (password === undefined) {
      throw new Error(
        `no user ${username} in the realm ${realm} (started with withUsers: ${String(options.withUsers)})`,
      );
    }
    const response = await fetch(`${baseUrl}/realms/${realm}/protocol/openid-connect/token`, {
      method: 'POST',
      body: new URLSearchParams({ grant_type: 'password', scope: 'openid', client_id: clientId, username, password }),
    });
    if (!response.ok) {
      throw new Error(`Keycloak refused a token of ${clientId} for ${username} in ${realm}: ${await response.text()}`);
    }
    return ((await response.json()) as { access_token: string }).access_token;
  }

  return {
    baseUrl,
    adminPassword,
    tenantsFile,
    async tokenFor(tenantId, username, variant = 'valid') {
      const token = await accessToken(tenantId, username, CLIENT_OF_VARIANT[variant]);
      if (variant === 'expired') await waitUntilExpired(token);
      return token;
    },
    untrustedIssuerToken() {
      const user = untrusted.users?.[0];
      if (user === undefined) throw new Error(`${FIXTURES}/untrusted-realm.json has no user`);
      return accessToken(untrusted.realm, user.username, CLIENT_OF_VARIANT.valid);
    },
    async stop() {
      await container.stop();
      await rm(directory, { recursive: true, force: true });
    },
  };
}

/** Waits by the clock of this process, which is the one that will judge the token. */
async function waitUntilExpired(token: string): Promise<void> {
  const { exp } = JSON.parse(Buffer.from(token.split('.')[1] ?? '', 'base64url').toString('utf8')) as { exp: number };
  while (Date.now() < exp * 1000) await sleep(exp * 1000 - Date.now());
}
