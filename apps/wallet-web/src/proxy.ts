import createMiddleware from 'next-intl/middleware';
import { type NextRequest, NextResponse } from 'next/server';
import { localeOfPath, routing } from './i18n/routing';
import { problemResponse } from './problem';
import { assertSameOrigin, OriginNotAllowedError } from './security/origin';
import { tenantOf } from './tenant/tenants';

const localized = createMiddleware(routing);

/** Files and Route Handlers. They choose no language, and the health endpoints need no tenant. */
const ANSWERS_FOR_ITSELF = /^\/(?:_next\/(?:static\/|image$)|health\/(?:live|ready)$|auth\/(?:login|callback)$)/;

function canBeDecoded(path: string): boolean {
  try {
    decodeURIComponent(path);
    return true;
  } catch {
    return false;
  }
}

/**
 * Runs before every request. There is no matcher on purpose: Next.js looks for a Server Action in a request to any
 * address, so an address left out here would be a way around the check of its origin.
 */
export function proxy(request: NextRequest): Response {
  const { pathname } = request.nextUrl;
  const locale = localeOfPath(pathname);
  if (request.method !== 'GET' && request.method !== 'HEAD') {
    // Next.js compares Origin and Host too, but answers 500 and lets a request without Origin pass.
    try {
      assertSameOrigin(request);
    } catch (error) {
      if (error instanceof OriginNotAllowedError) return problemResponse(error.code, locale);
      throw error;
    }
  }
  // Next.js would answer 500.
  if (!canBeDecoded(pathname)) return problemResponse('NOT_FOUND', locale);
  if (ANSWERS_FOR_ITSELF.test(pathname)) return NextResponse.next();
  if (tenantOf(request.headers)) return localized(request);

  // After a Server Action Next.js asks itself for the page of the redirect, but loses the Host of the tenant on the
  // way. It shows whatever page it gets; without one the browser asks for the right page itself.
  const forwardedHost = request.headers.get('x-forwarded-host');
  if (forwardedHost !== null && forwardedHost !== request.headers.get('host')) {
    return problemResponse('UNKNOWN_TENANT_HOST', locale);
  }

  // No page has this address, so it is the not-found page that answers, with status 404.
  const headers = new Headers(request.headers);
  headers.set('X-NEXT-INTL-LOCALE', locale);
  return NextResponse.rewrite(new URL(`/${locale}/unknown-tenant`, request.url), { request: { headers } });
}
