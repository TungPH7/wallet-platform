import { readdirSync, readFileSync } from 'node:fs';
import {
  KEYCLOAK_HOOK_TIMEOUT_MS,
  startTwoTenantKeycloak,
  type TwoTenantKeycloak,
} from '@wallet-platform/test-support';
import { afterAll, beforeAll, describe, expect, test } from 'vitest';
import { adminApi } from './admin-api';

type Client = { id: string; clientId: string; directAccessGrantsEnabled?: boolean };

const TENANT_REALMS = ['alpha', 'beta'];
const REDIRECT_URI = 'http://alpha.localhost/callback';
const REALMS_DIRECTORY = new URL('../keycloak/realms/', import.meta.url);
const read = (path: string, base: URL | string = import.meta.url): string => readFileSync(new URL(path, base), 'utf8');

describe('running realms', () => {
  let keycloak: TwoTenantKeycloak;

  beforeAll(async () => {
    keycloak = await startTwoTenantKeycloak({ withUsers: false });
    // The realm file holds no redirect address (scripts/seed-identity.sh sets it), and without one Keycloak
    // shows an error page instead of the login page.
    const [walletWeb] = (await adminApi(keycloak, 'alpha/clients?clientId=wallet-web')) as Client[];
    await adminApi(keycloak, `alpha/clients/${walletWeb?.id}`, {
      method: 'PUT',
      body: { ...walletWeb, redirectUris: [REDIRECT_URI] },
    });
  }, KEYCLOAK_HOOK_TIMEOUT_MS);

  afterAll(async () => {
    await keycloak?.stop();
  }, KEYCLOAK_HOOK_TIMEOUT_MS);

  async function loginPage(language: string): Promise<string> {
    const url = new URL(`${keycloak.baseUrl}/realms/alpha/protocol/openid-connect/auth`);
    url.search = new URLSearchParams({
      client_id: 'wallet-web',
      redirect_uri: REDIRECT_URI,
      response_type: 'code',
      scope: 'openid',
      code_challenge: 'E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM', // the example of RFC 7636, appendix B
      code_challenge_method: 'S256',
      ui_locales: language,
    }).toString();
    const response = await fetch(url);
    const html = await response.text();
    expect(response.status, html).toBe(200);
    expect(html).toContain('id="kc-form-login"');
    return html;
  }

  test('realmsDoNotAllowSelfRegistration_IT08', async () => {
    for (const realm of TENANT_REALMS) {
      expect(await adminApi(keycloak, realm), realm).toMatchObject({ realm, registrationAllowed: false });
    }
    expect(await loginPage('vi')).not.toContain('/login-actions/registration');
  });

  test('loginPageShowsTestEnvironmentNotice_IT07', async () => {
    const notices = ['vi', 'en'].map((language) => {
      const messages = read(`../keycloak/themes/wallet-platform/login/messages/messages_${language}.properties`);
      const notice = /^testEnvironmentNotice=(.+)$/m.exec(messages)?.[1];
      if (notice === undefined) throw new Error(`no testEnvironmentNotice in messages_${language}.properties`);
      return { language, notice };
    });
    expect(new Set(notices.map(({ notice }) => notice)).size).toBe(2);
    for (const { language, notice } of notices) expect(await loginPage(language)).toContain(notice);
  });

  test('noRunningDeployedRealmAllowsPasswordGrant', async () => {
    const testClients = (JSON.parse(read('../../test-fixtures/two-tenants/test-token-clients.json')) as Client[])
      .map(({ clientId }) => clientId)
      .sort();
    expect(testClients).toHaveLength(3);
    for (const realm of TENANT_REALMS) {
      const clients = (await adminApi(keycloak, `${realm}/clients`)) as Client[];
      expect(clients.map(({ clientId }) => clientId)).toContain('wallet-web');
      const withPasswordGrant = clients.filter((client) => client.directAccessGrantsEnabled !== false);
      expect(withPasswordGrant.map(({ clientId }) => clientId).sort(), realm).toEqual(testClients);
    }
  });
});

describe('realm files', () => {
  const files = readdirSync(REALMS_DIRECTORY).map((name) => ({ name, text: read(name, REALMS_DIRECTORY) }));

  test('realmFilesHoldNoUserOrSecret', () => {
    expect(files.map(({ name }) => name).sort()).toEqual(['alpha-realm.json', 'beta-realm.json']);
    // Keys of the realm format that carry an account or a credential, at any depth.
    const forbidden =
      /^(users|federatedUsers|credentials|password|secret|registrationAccessToken|privateKey|smtpServer)$/;
    for (const { name, text } of files) {
      const found: string[] = [];
      JSON.parse(text, (key, value: unknown) => {
        if (forbidden.test(key)) found.push(key);
        return value;
      });
      expect(found, name).toEqual([]);
    }
  });

  test('tenantRealmsDifferOnlyInTheirNames', () => {
    const [first, ...others] = files.map(
      ({ text }) => ({ ...JSON.parse(text), realm: '', displayName: '' }) as unknown,
    );
    for (const other of others) expect(other).toEqual(first);
  });
});
