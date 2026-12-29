import 'server-only';
import { randomUUID } from 'node:crypto';
import type { Receipt } from './receipts';

/** What the server keeps for one signed-in browser. Times are in milliseconds since 1970. */
export interface StoredSession {
  tenantId: string;
  subject: string;
  displayName: string;
  accessToken: string;
  /** When the access token expires. */
  expiresAt: number;
  refreshToken: string;
  /** When Keycloak stops taking the refresh token. */
  endsAt: number;
  /** The last transfers made in this session, for the page that follows each of them. */
  receipts?: Receipt[];
  /** Set while a new access token is being fetched, so that all who need it wait for the same one. */
  refreshing?: Promise<string>;
}

/** The sessions of this process. A restart ends them all; the login that follows needs no password (decision 0034). */
export class SessionStore {
  private readonly sessions = new Map<string, StoredSession>();

  get size(): number {
    return this.sessions.size;
  }

  create(session: StoredSession): string {
    for (const [id, { endsAt }] of this.sessions) if (endsAt <= Date.now()) this.sessions.delete(id);
    const id = randomUUID();
    this.sessions.set(id, session);
    return id;
  }

  find(id: string): StoredSession | undefined {
    const session = this.sessions.get(id);
    return session && session.endsAt > Date.now() ? session : undefined;
  }

  delete(id: string): void {
    this.sessions.delete(id);
  }
}

const KEY = Symbol.for('wallet-web.sessions');

/** Next.js bundles pages, actions and route handlers apart, each with its own modules. They share only the global. */
export function sessions(): SessionStore {
  const shared = globalThis as { [KEY]?: SessionStore };
  return (shared[KEY] ??= new SessionStore());
}
