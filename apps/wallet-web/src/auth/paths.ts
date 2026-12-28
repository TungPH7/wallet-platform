import type { Locale } from '@wallet-platform/platform-support';
import { localeOfPath, localePath } from '../i18n/routing';

/** Keycloak returns the browser to exactly this address: scripts/seed-identity.sh registers it. */
export const CALLBACK_PATH = '/auth/callback';

/** Starts the login, and comes back to a page of this application afterwards. */
export function loginPath(returnTo: string): string {
  return `/auth/login?${new URLSearchParams({ returnTo })}`;
}

export function signInFailedPath(locale: Locale, code: string): string {
  return `${localePath(locale, '/sign-in-failed')}?${new URLSearchParams({ code })}`;
}

/** Five of these, with the rest of their attempts, fit into the one cookie that keeps them. */
const LONGEST_RETURN_PATH = 256;

/** The path to return to after the login. An address outside this application, or a long one, becomes the home page. */
export function safeReturnPath(address: string | null, origin: string): string {
  if (!address?.startsWith('/') || !URL.canParse(address, origin)) return '/';
  const url = new URL(address, origin);
  if (url.origin !== origin) return '/';
  const path = url.pathname + url.search;
  return path.length <= LONGEST_RETURN_PATH ? path : localePath(localeOfPath(path));
}
