import 'server-only';
import type { TenantConfig } from '@wallet-platform/platform-support';
import { headers } from 'next/headers';
import { tenantOf } from '../tenant/tenants';
import { sessionCookie } from './cookies';
import { refresh } from './identity';
import { sessions, type StoredSession } from './session-store';

export interface Session {
  tenantId: string;
  subject: string;
  displayName: string;
  accessToken: string;
  /** When the access token expires, in milliseconds since 1970. */
  expiresAt: number;
}

export interface CurrentSession {
  id: string;
  tenant: TenantConfig;
  stored: StoredSession;
}

/** A token with less time left than this is replaced before it is used. */
const REFRESH_MARGIN_MS = 30_000;

/** The session of the browser whose request is being answered. Pages, Server Actions and Route Handlers can ask. */
export async function getSession(): Promise<Session | null> {
  const current = await currentSession();
  if (!current) return null;
  const { tenantId, subject, displayName, accessToken, expiresAt } = current.stored;
  return { tenantId, subject, displayName, accessToken, expiresAt };
}

export async function currentSession(): Promise<CurrentSession | undefined> {
  const tenant = tenantOf(await headers());
  const { id } = await sessionCookie();
  if (!tenant || !id) return undefined;
  const stored = sessions().find(id);
  return stored?.tenantId === tenant.id ? { id, tenant, stored } : undefined;
}

/** Starts a session. Only a Route Handler or a Server Action can: a page cannot set cookies. */
export async function openSession(session: StoredSession): Promise<void> {
  const cookie = await sessionCookie();
  // The browser gets a new name for its session with every login, and the old one opens nothing.
  if (cookie.id) sessions().delete(cookie.id);
  cookie.id = sessions().create(session);
  await cookie.save();
}

/** An access token that is good for a while. Fails with an IdentityError when Keycloak gives no new one. */
export function freshAccessToken({ tenant, stored }: CurrentSession): string | Promise<string> {
  if (stored.expiresAt - Date.now() > REFRESH_MARGIN_MS) return stored.accessToken;
  stored.refreshing ??= refresh(tenant, stored)
    .then((tokens) => Object.assign(stored, tokens).accessToken)
    .finally(() => delete stored.refreshing);
  return stored.refreshing;
}
