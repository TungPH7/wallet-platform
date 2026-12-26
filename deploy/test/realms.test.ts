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
const LANGUAGES = ['vi', 'en'];
// Keycloak serves the account console and its REST API only while the client `account` is enabled;
// `account-console` is the client the console logs in with.
const ACCOUNT_CLIENTS = ['account', 'account-console'];
// The admin console for administrators who live in the tenant realm. There are none: administration goes through the
// realm `master`, which keeps its own client of this name.
const ADMIN_CONSOLE_CLIENT = 'security-admin-console';
// Title of the page that Keycloak builds outside the theme for `response_mode=form_post`; it has no notice.
const FORM_POST_PAGE = 'OIDC Form_Post Response';
// Exempt from the notice, by name: plain files that Keycloak serves without the theme, for an application to load in a
// hidden frame. The exemption holds only while they show no text.
const SCRIPT_ONLY_FRAMES = [
  '/protocol/openid-connect/login-status-iframe.html',
  '/protocol/openid-connect/3p-cookies/step1.html',
  '/protocol/openid-connect/3p-cookies/step2.html',
];
const REDIRECT_URI = 'http://alpha.localhost/callback';
const REALMS_DIRECTORY = new URL('../keycloak/realms/', import.meta.url);
const read = (path: string, base: URL | string = import.meta.url): string => readFileSync(new URL(path, base), 'utf8');

/** The notice in one language, read from the message file of the theme. */
function noticeIn(language: string): string {
  const messages = read(`../keycloak/themes/wallet-platform/login/messages/messages_${language}.properties`);
  const notice = /^testEnvironmentNotice=(.+)$/m.exec(messages)?.[1];
  if (notice === undefined) throw new Error(`no testEnvironmentNotice in messages_${language}.properties`);
  return notice;
}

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

  /** The authorization request of the wallet application, sent under a given client id. */
  function loginPath(language: string, clientId = 'wallet-web'): string {
    const query = new URLSearchParams({
      client_id: clientId,
      redirect_uri: REDIRECT_URI,
      response_type: 'code',
      scope: 'openid',
      code_challenge: 'E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM', // the example of RFC 7636, appendix B
      code_challenge_method: 'S256',
      ui_locales: language,
    });
    return `/protocol/openid-connect/auth?${query}`;
  }

  /** What a browser gets at a path of a realm, without following a redirect. */
  async function visit(
    realm: string,
    path: string,
    language = 'vi',
    form?: URLSearchParams,
  ): Promise<{ status: number; html: string }> {
    const response = await fetch(`${keycloak.baseUrl}/realms/${realm}${path}`, {
      ...(form && { method: 'POST', body: form }),
      headers: { accept: 'text/html', 'accept-language': language },
      redirect: 'manual',
    });
    return { status: response.status, html: await response.text() };
  }

  async function loginPage(language: string): Promise<string> {
    const { status, html } = await visit('alpha', loginPath(language), language);
    expect(status, html).toBe(200);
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
    expect(noticeIn('vi')).not.toBe(noticeIn('en'));
    for (const language of LANGUAGES) expect(await loginPage(language)).toContain(noticeIn(language));
  });

  test('everyPageReachableWithoutLoginShowsTestEnvironmentNotice_IT07', async () => {
    const pages = (language: string): [path: string, status: number][] => [
      [loginPath(language), 200],
      [loginPath(language, 'no-such-client'), 400],
      ['/protocol/openid-connect/logout', 200],
      ['/device', 200],
      ['/login-actions/authenticate', 400],
      ['/login-actions/reset-credentials', 400],
      ['/login-actions/registration', 400],
      ['/login-actions/required-action', 400],
      ['/login-actions/action-token', 400],
      ['/broker/none/login', 400],
      ['/no-such-page', 404],
    ];
    for (const language of LANGUAGES) {
      for (const [path, status] of pages(language)) {
        const page = await visit('alpha', path, language);
        expect(page.status, path).toBe(status);
        expect(page.html, `${path} in ${language}`).toContain(noticeIn(language));
      }
    }
  });

  test('scriptOnlyFramesShowNoText_IT07', async () => {
    for (const path of SCRIPT_ONLY_FRAMES) {
      const { status, html } = await visit('alpha', path);
      expect(status, path).toBe(200);
      expect(html, path).toContain('<script');
      const text = html
        .replaceAll(/<!--[\s\S]*?-->|<(script|style)\b[\s\S]*?<\/\1>/gi, '')
        .replaceAll(/<[^>]*>/g, '')
        .trim();
      expect(text, path).toBe('');
    }
  });

  test('accountConsoleIsNotServed_IT07', async () => {
    for (const realm of TENANT_REALMS) {
      for (const path of ['/account', '/account/', '/account/account-security/signing-in', '/account/v1alpha1']) {
        const page = await visit(realm, path);
        expect(page.status, `${realm}${path}`).toBe(404);
        expect(page.html, `${realm}${path}`).toContain(noticeIn('vi'));
      }
      for (const clientId of ACCOUNT_CLIENTS) {
        const login = await visit(realm, loginPath('vi', clientId));
        expect(login.status, `${realm} ${clientId}`).toBe(400);
        expect(login.html).not.toContain('id="kc-form-login"');
      }
    }
  });

  test('adminConsoleClientOpensNoFormPostPage_IT07', async () => {
    const path = '/protocol/openid-connect/auth';
    for (const realm of TENANT_REALMS) {
      for (const responseMode of ['form_post', 'form_post.jwt']) {
        const request = new URLSearchParams({
          client_id: ADMIN_CONSOLE_CLIENT,
          redirect_uri: `${keycloak.baseUrl}/admin/${realm}/console/`,
          response_type: 'code',
          scope: 'openid',
          prompt: 'none',
          code_challenge: 'E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM',
          code_challenge_method: 'S256',
          response_mode: responseMode,
        });
        const answers = {
          GET: await visit(realm, `${path}?${request}`),
          POST: await visit(realm, path, 'vi', request),
        };
        for (const [method, { status, html }] of Object.entries(answers)) {
          expect(html, `${realm} ${method} ${responseMode}`).not.toContain(FORM_POST_PAGE);
          expect(status, `${realm} ${method} ${responseMode}`).toBe(400);
          expect(html).toContain(noticeIn('vi'));
        }
      }
    }
  });

  test('pushedAuthorizationRequestsAreOff_IT07', async () => {
    const form = new URLSearchParams({ client_id: 'wallet-web' });
    for (const realm of TENANT_REALMS) {
      const { status, html } = await visit(realm, '/protocol/openid-connect/ext/par/request', 'vi', form);
      expect(status, realm).toBe(404);
      expect(html).toContain(noticeIn('vi'));
    }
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
    // Any key that sounds like a credential is refused, so that a field Keycloak adds later is caught too.
    // A key that only sounds like one goes into this list with the reason.
    const harmless = [
      'resetPasswordAllowed', // a switch: whether the login page offers "forgot password"
    ];
    const accounts = /^(users|federatedUsers)$/;
    const credentials = /secret|password|credential|privateKey|registrationAccessToken|smtpServer/i;
    for (const { name, text } of files) {
      const found: string[] = [];
      JSON.parse(text, (key, value: unknown) => {
        if ((accounts.test(key) || credentials.test(key)) && !harmless.includes(key)) found.push(key);
        return value;
      });
      expect(found, name).toEqual([]);
    }
  });

  test('realmFilesDisableTheAccountAndAdminConsoles', () => {
    for (const { name, text } of files) {
      const { clients } = JSON.parse(text) as { clients: { clientId: string; enabled: boolean }[] };
      for (const clientId of [...ACCOUNT_CLIENTS, ADMIN_CONSOLE_CLIENT]) {
        expect(clients.find((client) => client.clientId === clientId)?.enabled, `${clientId} in ${name}`).toBe(false);
      }
    }
  });

  test('tenantRealmsDifferOnlyInTheirNames', () => {
    const [first, ...others] = files.map(
      ({ text }) => ({ ...JSON.parse(text), realm: '', displayName: '' }) as unknown,
    );
    for (const other of others) expect(other).toEqual(first);
  });
});
