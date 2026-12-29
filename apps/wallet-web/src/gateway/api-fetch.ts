import 'server-only';
import { request as httpRequest } from 'node:http';
import { request as httpsRequest } from 'node:https';
import { buffer } from 'node:stream/consumers';
import type { Locale } from '@wallet-platform/platform-support';
import { getLocale } from 'next-intl/server';
import { redirect } from 'next/navigation';
import { IdentityError, logIdentityError } from '../auth/identity';
import { loginPath } from '../auth/paths';
import { currentSession, freshAccessToken } from '../auth/session';
import { sessions } from '../auth/session-store';
import { readConfig } from '../config';
import { localePath } from '../i18n/routing';
import { problemResponse } from '../problem';

export interface ApiInit {
  method?: string;
  headers?: HeadersInit;
  body?: string;
}

/**
 * Calls the API as the signed-in user, for the tenant of the current request and in its language. A failure on the
 * way has the same form as an error of the API: an answer with a `code`. Without a session, or when Keycloak has
 * ended it, the user is sent to the login; that is an error thrown by redirect(), so do not catch it.
 */
export async function apiFetch(path: string, init: ApiInit = {}): Promise<Response> {
  const locale = await getLocale();
  const current = await currentSession();
  if (!current) redirect(loginPath(localePath(locale)));

  let accessToken: string;
  try {
    accessToken = await freshAccessToken(current);
  } catch (error) {
    if (!(error instanceof IdentityError)) throw error;
    logIdentityError(error);
    if (error.code !== 'UNAUTHENTICATED') return problemResponse(error.code, locale);
    sessions().delete(current.id);
    redirect(loginPath(localePath(locale)));
  }

  const headers = new Headers(init.headers);
  headers.set('Host', current.tenant.host);
  headers.set('Authorization', `Bearer ${accessToken}`);
  headers.set('Accept-Language', locale);
  return callGateway(path, { ...init, headers }, locale);
}

/** Not with fetch(): the one of Node.js replaces the Host header without a word (decision 0034). */
async function callGateway(path: string, init: ApiInit & { headers: Headers }, locale: Locale): Promise<Response> {
  const { gatewayUrl, gatewayTimeoutMs } = readConfig();
  const url = new URL(path, gatewayUrl);
  if (url.origin !== new URL(gatewayUrl).origin) throw new TypeError('the path leads away from the gateway');

  const method = init.method ?? 'GET';
  const start = performance.now();
  // Neither the message of an error nor the query: nobody checks what they hold.
  const log = (what: string): void =>
    console.warn(`gateway: ${what}: ${method} ${url.pathname} after ${Math.round(performance.now() - start)} ms`);
  const signal = AbortSignal.timeout(gatewayTimeoutMs);
  try {
    return await new Promise<Response>((resolve, reject) => {
      const send = url.protocol === 'https:' ? httpsRequest : httpRequest;
      const options = { method, headers: Object.fromEntries(init.headers), signal };
      send(url, options, (incoming) => {
        const headers = new Headers();
        for (const [name, values = []] of Object.entries(incoming.headersDistinct)) {
          for (const value of values) headers.append(name, value);
        }
        // Read to the end here, so that the limit covers the body too.
        buffer(incoming).then(
          (body) => resolve(new Response(body.length > 0 ? body : null, { status: incoming.statusCode, headers })),
          reject,
        );
      })
        .on('error', reject)
        .end(init.body);
    });
  } catch (error) {
    if (signal.aborted) {
      log('UPSTREAM_TIMEOUT');
      return problemResponse('UPSTREAM_TIMEOUT', locale);
    }
    log(`UPSTREAM_UNAVAILABLE (${(error as NodeJS.ErrnoException).code ?? 'no code'})`);
    return problemResponse('UPSTREAM_UNAVAILABLE', locale);
  }
}
