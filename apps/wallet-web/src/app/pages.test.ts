import { messageFor, type TenantConfig } from '@wallet-platform/platform-support';
import { createElement, type ReactNode } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import { fixtureTenants, type TestEnvironment, testEnvironment } from '../../test/environment';
import { messages, request } from '../../test/next-request';
import { openSession } from '../auth/session';
import requestConfig from '../i18n/request';
import UnknownPage from './[locale]/[...rest]/page';
import PageError from './[locale]/error';
import LocaleLayout, { generateMetadata } from './[locale]/layout';
import NotFoundPage from './[locale]/not-found';
import HomePage from './[locale]/page';
import SignInFailedPage from './[locale]/sign-in-failed/page';
import { GET as live } from './health/live/route';
import { GET as ready } from './health/ready/route';

vi.mock('next/headers', () => import('../../test/next-request'));
vi.mock('next-intl/server', () => import('../../test/next-request'));
vi.mock('next/navigation', async (original) => ({
  ...(await original<object>()),
  usePathname: () => (request.locale === 'en' ? '/en/some/page' : '/some/page'),
  useParams: () => ({ locale: request.locale }),
}));
// On the server Next.js hands the messages of the request to this component; here the test does.
vi.mock('next-intl', async (original) => {
  const library = await original<typeof import('next-intl')>();
  return {
    ...library,
    NextIntlClientProvider: ({ children }: { children: ReactNode }) =>
      createElement(library.NextIntlClientProvider, {
        locale: request.locale,
        messages: messages[request.locale],
        timeZone: 'UTC',
        children,
      }),
  };
});

const LOCALES = ['vi', 'en'] as const;

let environment: TestEnvironment;
let tenant: TenantConfig;

beforeEach(() => {
  [tenant] = fixtureTenants();
  environment = testEnvironment([tenant], 'http://gateway.invalid');
  for (const [name, value] of Object.entries(environment.variables)) vi.stubEnv(name, value);
  Object.assign(request, { host: tenant.host, locale: 'vi' });
  request.cookies.clear();
});

afterEach(() => {
  environment.remove();
  vi.unstubAllEnvs();
  vi.restoreAllMocks();
});

const params = (locale: string) => ({ params: Promise.resolve({ locale }) });
const frame = async (locale: string): Promise<string> =>
  renderToStaticMarkup(await LocaleLayout({ ...params(locale), children: 'the page' }));
const home = async (locale: string, signOut?: string): Promise<string> =>
  renderToStaticMarkup(await HomePage({ ...params(locale), searchParams: Promise.resolve({ signOut }) }));

const signIn = (): Promise<void> =>
  openSession({
    tenantId: tenant.id,
    subject: 'some-user',
    displayName: 'Some <User>',
    accessToken: 'some-access',
    expiresAt: Date.now() + 60_000,
    refreshToken: 'some-refresh',
    endsAt: Date.now() + 60_000,
  });

test('theFrameHasNoticeBrandLanguagesAndLogin', async () => {
  for (const locale of LOCALES) {
    const html = await frame(locale);
    expect(html).toContain(messages[locale].frame.testEnvironment);
    expect(html).toContain(tenant.displayName);
    expect(html).toContain('the page');
    expect(html).toContain(messages[locale].frame.signIn);
    expect(html).not.toContain(messages[locale].frame.signOut);
    expect(html).toContain('href="/en/some/page"');
    expect(await generateMetadata()).toEqual({ title: tenant.displayName });
  }
});

test('aSignedInUserSeesTheirNameAndTheLogoutAndNoToken', async () => {
  await signIn();

  const html = (await frame('vi')) + (await home('vi'));

  expect(html).toContain('Some &lt;User&gt;');
  expect(html).toContain(messages.vi.frame.signOut);
  expect(html).not.toContain(messages.vi.frame.signIn);
  expect(html).not.toMatch(/some-(access|refresh)/);
});

test('anUnknownHostGetsAFrameWithoutBrandAndLogin', async () => {
  request.host = 'unknown.localhost';

  const html = (await frame('en')) + renderToStaticMarkup(await NotFoundPage());

  expect(html).toContain(messages.en.frame.testEnvironment);
  expect(html).toContain(messageFor('UNKNOWN_TENANT_HOST', 'en'));
  expect(html).not.toContain(tenant.displayName);
  expect(html).not.toContain(messages.en.frame.signIn);
  expect(await generateMetadata()).toEqual({ title: messages.en.frame.unknownTenant });
});

test('theHomePageSaysWhenKeycloakHasKeptItsSession', async () => {
  for (const locale of LOCALES) {
    request.locale = locale;
    const text = messages[locale].home.signOutIncomplete;
    expect(text).toBeTruthy();
    expect(await home(locale, 'incomplete')).toContain(text);
    expect(await home(locale)).not.toContain(text);
    expect(await home(locale, 'Call-this-number')).not.toContain('Call-this-number');
  }
  await signIn();
  expect(await home('en', 'incomplete')).not.toContain(messages.en.home.signOutIncomplete);
});

test('pagesForFailuresSpeakBothLanguages', async () => {
  for (const locale of LOCALES) {
    request.locale = locale;
    const failed = await SignInFailedPage({ searchParams: Promise.resolve({ code: 'UPSTREAM_UNAVAILABLE' }) });
    expect(renderToStaticMarkup(failed)).toContain(messageFor('UPSTREAM_UNAVAILABLE', locale));
    expect(renderToStaticMarkup(await NotFoundPage())).toContain(messageFor('NOT_FOUND', locale));
    const { NextIntlClientProvider } = await import('next-intl');
    const error = createElement(PageError, { reset: () => {} });
    const html = renderToStaticMarkup(createElement(NextIntlClientProvider, null, error));
    expect(html).toContain(messages[locale].failure.title);
  }
});

test('anAddressWithoutAPageOrLanguageIsNotFound', async () => {
  expect(() => UnknownPage()).toThrow(expect.objectContaining({ digest: expect.stringContaining('404') }));
  await expect(frame('fr')).rejects.toMatchObject({ digest: expect.stringContaining('404') });
});

test('theMessagesFollowTheRequestAndFallBackToVietnamese', async () => {
  const messagesOf = async (locale: string | undefined) =>
    (await requestConfig({ requestLocale: Promise.resolve(locale) })).messages;

  expect(await messagesOf('en')).toBe(messages.en);
  expect(await messagesOf('fr')).toBe(messages.vi);
  expect(await messagesOf(undefined)).toBe(messages.vi);
});

test('readinessNeedsTheTenantsFile', async () => {
  expect(live().status).toBe(200);
  expect(ready().status).toBe(200);

  const log = vi.spyOn(console, 'error').mockReturnValue();
  vi.stubEnv('WALLETPLATFORM_TENANTS_FILE', 'no-such-file.yaml');

  expect(ready().status).toBe(503);
  expect(live().status).toBe(200);
  expect(log).toHaveBeenCalledWith(expect.stringContaining('no-such-file.yaml'));
});
