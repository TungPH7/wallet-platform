import type { TenantConfig } from '@wallet-platform/platform-support';
import { NextRequest } from 'next/server';
import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import { fixtureTenants, type TestEnvironment, testEnvironment } from '../test/environment';
import { register } from './instrumentation';
import * as proxyModule from './proxy';
import { stopOnInvalidConfig } from './startup';

const { proxy } = proxyModule;

let environment: TestEnvironment;
let tenant: TenantConfig;
let origin: string;

beforeEach(() => {
  [tenant] = fixtureTenants();
  environment = testEnvironment([tenant], 'http://gateway.invalid');
  for (const [name, value] of Object.entries(environment.variables)) vi.stubEnv(name, value);
  origin = `http://${tenant.host}:${environment.variables.WALLET_WEB_PUBLIC_PORT}`;
});

afterEach(() => {
  environment.remove();
  vi.unstubAllEnvs();
  vi.restoreAllMocks();
});

const send = (path: string, method = 'GET', headers: Record<string, string> = {}): Response =>
  proxy(new NextRequest(`http://localhost${path}`, { method, headers: { Host: tenant.host, ...headers } }));

const rewrittenTo = (answer: Response): string =>
  new URL(answer.headers.get('x-middleware-rewrite') ?? 'none:').pathname;

test('everyMethodThatCanChangeStateNeedsTheOriginOfTheTenant', async () => {
  for (const method of ['POST', 'PUT', 'PATCH', 'DELETE']) {
    for (const headers of [{ Origin: 'http://evil.localhost' }, { Origin: `${origin}.evil.example` }, {}]) {
      const refused = send('/en', method, headers as Record<string, string>);
      expect(refused.status).toBe(403);
      expect(await refused.json()).toMatchObject({ code: 'ORIGIN_NOT_ALLOWED' });
    }
    expect(send('/en', method, { Origin: origin }).status).toBe(200);
  }
  expect(send('/', 'POST', { Origin: origin, Host: 'unknown.localhost' }).status).toBe(403);
});

test('theAddressDecidesTheLanguage', () => {
  expect(rewrittenTo(send('/'))).toBe('/vi');
  expect(rewrittenTo(send('/a/b'))).toBe('/vi/a/b');
  expect(send('/en/a').headers.get('x-middleware-rewrite')).toBeNull();
  expect(rewrittenTo(send('/a', 'GET', { Host: 'unknown.localhost' }))).toBe('/vi/unknown-tenant');
  expect(rewrittenTo(send('/en/a', 'GET', { Host: 'unknown.localhost' }))).toBe('/en/unknown-tenant');
});

test('filesAndRouteHandlersAnswerForThemselvesButOnlyWhenRead', async () => {
  // Without a matcher Next.js runs the proxy for every request, so no address hides a Server Action from it.
  expect(proxyModule).not.toHaveProperty('config');
  const passed = (path: string): boolean => send(path).headers.get('x-middleware-next') === '1';

  for (const path of ['/health/live', '/health/ready', '/auth/login', '/auth/callback', '/_next/static/a.js']) {
    expect(passed(path) && rewrittenTo(send(path)) === '', path).toBe(true);
    expect(send(path, 'POST', { Origin: 'http://evil.localhost' }).status, path).toBe(403);
  }
  for (const path of ['/', '/health', '/health/live/x', '/auth', '/auth/logout', '/auth/login/x', '/x.png']) {
    expect(rewrittenTo(send(path)), path).not.toBe('');
  }
});

test('aRequestOfNextJsToItselfIsNotAnsweredWithAPage', async () => {
  // After a Server Action it fetches the page of the redirect, but without the Host of the tenant.
  const answer = send('/en', 'GET', { Host: 'localhost', 'X-Forwarded-Host': tenant.host });

  expect(answer.status).toBe(404);
  expect(await answer.json()).toMatchObject({ code: 'UNKNOWN_TENANT_HOST' });
});

test('theServerStartsOnlyWithACompleteConfiguration', async () => {
  const exit = vi.spyOn(process, 'exit').mockReturnValue(undefined as never);
  const log = vi.spyOn(console, 'error').mockReturnValue();
  vi.stubEnv('NEXT_RUNTIME', 'nodejs');

  await register();
  expect(exit).not.toHaveBeenCalled();

  vi.stubEnv('WALLET_WEB_CLIENT_SECRET', '');
  stopOnInvalidConfig();
  expect(exit).toHaveBeenCalledWith(1);
  expect(log).toHaveBeenCalledWith('invalid configuration: WALLET_WEB_CLIENT_SECRET is not set');
});
