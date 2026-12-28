import { publicOrigin, readConfig } from '../config';
import { tenantOf } from '../tenant/tenants';

export class OriginNotAllowedError extends Error {
  readonly code = 'ORIGIN_NOT_ALLOWED';

  constructor() {
    super('the request does not come from a page of this tenant');
  }
}

/**
 * Refuses a request that a page of another origin has sent (decision 0025, point 20). Every Server Action and every
 * Route Handler that changes state calls it. A request without an Origin header is refused too: browsers send the
 * header with every request that is neither GET nor HEAD.
 */
export function assertSameOrigin(request: { headers: Headers }): void {
  const tenant = tenantOf(request.headers);
  if (!tenant || request.headers.get('origin') !== publicOrigin(readConfig(), tenant)) {
    throw new OriginNotAllowedError();
  }
}
