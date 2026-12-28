import { completeSignIn, IdentityError, logIdentityError } from '../../../auth/identity';
import { signInFailedPath } from '../../../auth/paths';
import { openSession } from '../../../auth/session';
import { takeAttempt } from '../../../auth/sign-in-attempts';
import { publicOrigin, readConfig } from '../../../config';
import { localeOfPath } from '../../../i18n/routing';
import { problemResponse } from '../../../problem';
import { tenantOf } from '../../../tenant/tenants';

/** Keycloak sends the browser here after the login. */
export async function GET(request: Request): Promise<Response> {
  const tenant = tenantOf(request.headers);
  if (!tenant) return problemResponse('UNKNOWN_TENANT_HOST', 'vi');
  const goTo = (path: string): Response =>
    new Response(null, {
      status: 303,
      headers: { Location: publicOrigin(readConfig(), tenant) + path, 'Cache-Control': 'no-store' },
    });

  const { search, searchParams } = new URL(request.url);
  const { attempt, returnTo } = await takeAttempt(searchParams.get('state'));
  const locale = localeOfPath(returnTo);
  if (!attempt) return goTo(signInFailedPath(locale, 'UNAUTHENTICATED'));
  try {
    await openSession(await completeSignIn(tenant, search, attempt));
  } catch (error) {
    if (!(error instanceof IdentityError)) throw error;
    logIdentityError(error);
    return goTo(signInFailedPath(locale, error.code));
  }
  return goTo(returnTo);
}
