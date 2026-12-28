'use server';

import { getLocale } from 'next-intl/server';
import { headers } from 'next/headers';
import { redirect } from 'next/navigation';
import { localePath } from '../i18n/routing';
import { assertSameOrigin } from '../security/origin';
import { sessionCookie } from './cookies';
import { endIdentitySession, IdentityError, logIdentityError } from './identity';
import { currentSession } from './session';
import { sessions } from './session-store';

/** Ends the session here and in Keycloak, then shows the home page, which says so when Keycloak has kept its own. */
export async function logout(): Promise<void> {
  assertSameOrigin({ headers: await headers() });
  const home = localePath(await getLocale());
  const current = await currentSession();
  (await sessionCookie()).destroy();
  if (!current) redirect(home);

  // The session here ends first, and whatever Keycloak does.
  sessions().delete(current.id);
  let ended = true;
  try {
    await endIdentitySession(current.tenant, current.stored);
  } catch (error) {
    if (!(error instanceof IdentityError)) throw error;
    logIdentityError(error);
    ended = false;
  }
  redirect(ended ? home : `${home}?signOut=incomplete`);
}
