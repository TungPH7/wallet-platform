import 'server-only';
import { getIronSession, type IronSession } from 'iron-session';
import { cookies } from 'next/headers';
import { readConfig } from '../config';
import type { SignInAttempt } from './identity';

// Browsers that know the prefix take such a cookie only with Secure, HttpOnly and Path=/, and without Domain; the
// others apply the rules of __Host-, which it starts with (decision 0034).
const PREFIX = '__Host-Http-wallet-';
/** As long as a session of Keycloak lasts at most, unless its realm says otherwise. */
const SESSION_SECONDS = 10 * 60 * 60;

async function sealedCookie<T extends object>(name: string, ttl: number): Promise<IronSession<T>> {
  return getIronSession<T>(await cookies(), {
    cookieName: PREFIX + name,
    password: readConfig().sessionSecret,
    ttl: ttl + 60, // the library takes a minute off for the lifetime of the cookie
    cookieOptions: { httpOnly: true, secure: true, sameSite: 'lax', path: '/' },
  });
}

/** Names the session in the store of the server. No token is in it. */
export const sessionCookie = (): Promise<IronSession<{ id?: string }>> => sealedCookie('session', SESSION_SECONDS);

/** Ties the answers of Keycloak to the browser that has asked for them. */
export const signInCookie = (): Promise<IronSession<{ attempts?: SignInAttempt[] }>> =>
  sealedCookie('sign-in', Math.ceil(readConfig().signInTimeoutMs / 1000));
