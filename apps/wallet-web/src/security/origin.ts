import { publicOrigin, readConfig } from '../config';
import { tenantOf } from '../tenant/tenants';

export class OriginNotAllowedError extends Error {
  readonly code = 'ORIGIN_NOT_ALLOWED';

  constructor() {
    super('the request does not come from a page of this tenant');
  }
}

/**
 * Refuses a request that a page of another origin has sent (decision 0025, point 20). The proxy calls it for every
 * request that is neither GET nor HEAD, and every Server Action and Route Handler that changes state calls it again.
 * The two steps of the login do not: they are GET, and the state parameter guards the one that opens a session.
 * A request without an Origin header is refused too: browsers send it with every request that is neither GET nor HEAD.
 */
export function assertSameOrigin(request: { headers: Headers }): void {
  const tenant = tenantOf(request.headers);
  if (!tenant || request.headers.get('origin') !== publicOrigin(readConfig(), tenant)) {
    throw new OriginNotAllowedError();
  }
}
