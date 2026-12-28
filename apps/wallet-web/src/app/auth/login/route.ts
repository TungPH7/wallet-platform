import { startSignIn } from '../../../auth/identity';
import { safeReturnPath } from '../../../auth/paths';
import { rememberAttempt } from '../../../auth/sign-in-attempts';
import { publicOrigin, readConfig } from '../../../config';
import { localeOfPath } from '../../../i18n/routing';
import { problemResponse } from '../../../problem';
import { tenantOf } from '../../../tenant/tenants';

/** Sends the browser to the login page of the tenant. */
export async function GET(request: Request): Promise<Response> {
  const tenant = tenantOf(request.headers);
  if (!tenant) return problemResponse('UNKNOWN_TENANT_HOST', 'vi');

  const wanted = new URL(request.url).searchParams.get('returnTo');
  const returnTo = safeReturnPath(wanted, publicOrigin(readConfig(), tenant));
  const { url, attempt } = await startSignIn(tenant, returnTo, localeOfPath(returnTo));
  await rememberAttempt(attempt);
  return new Response(null, { status: 303, headers: { Location: url.href, 'Cache-Control': 'no-store' } });
}
