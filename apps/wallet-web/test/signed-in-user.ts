import type { TenantConfig } from '@wallet-platform/platform-support';
import { NextIntlClientProvider } from 'next-intl';
import { createElement, type ReactNode } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { afterAll, afterEach, beforeAll, beforeEach, vi } from 'vitest';
import { openSession } from '../src/auth/session';
import { fixtureTenants, type TestEnvironment, testEnvironment } from './environment';
import { FakeGateway, type GatewayRequest } from './fake-gateway';
import { messages, request } from './next-request';

export const LOCALES = ['vi', 'en'] as const;

export const WALLET = { walletNumber: '0987654321', currency: 'VND', balance: 1_000_000 };

/** The text of a page, with the spaces that a number may hold turned into plain ones. */
export const textOf = (html: string): string => html.replaceAll(/<[^>]*>/g, ' ').replaceAll(/\s+/g, ' ');

/** What a browser gets for a page or a part of it. */
export function render(element: ReactNode): string {
  const { locale } = request;
  return renderToStaticMarkup(
    createElement(NextIntlClientProvider, { locale, messages: messages[locale], timeZone: 'UTC', children: element }),
  );
}

export interface SignedInUser {
  gateway: FakeGateway;
  tenant: TenantConfig;
  origin: string;
  transfers(): GatewayRequest[];
}

/** Gives every test of a file a signed-in user and a gateway that knows nothing. The file mocks Next.js itself. */
export function signedInUser(): SignedInUser {
  const user = {
    transfers: () => user.gateway.requests.filter(({ method }) => method === 'POST'),
  } as SignedInUser;
  let environment: TestEnvironment;

  beforeAll(async () => {
    user.gateway = await FakeGateway.start();
  });
  afterAll(() => user.gateway.stop());

  beforeEach(async () => {
    [user.tenant] = fixtureTenants();
    environment = testEnvironment([user.tenant], user.gateway.origin);
    for (const [name, value] of Object.entries(environment.variables)) vi.stubEnv(name, value);
    user.origin = `http://${user.tenant.host}:${environment.variables.WALLET_WEB_PUBLIC_PORT}`;
    Object.assign(request, { host: user.tenant.host, origin: user.origin, locale: 'vi' });
    request.cookies.clear();
    user.gateway.requests.length = 0;
    user.gateway.delayMs = 0;
    user.gateway.answer = () => ({ status: 404 });
    await openSession({
      tenantId: user.tenant.id,
      subject: 'some-user',
      displayName: 'Some User',
      accessToken: 'some-access',
      expiresAt: Date.now() + 300_000,
      refreshToken: 'some-refresh',
      endsAt: Date.now() + 1_800_000,
    });
  });
  afterEach(() => {
    environment.remove();
    request.origin = undefined;
    vi.unstubAllEnvs();
    vi.restoreAllMocks();
  });
  return user;
}
