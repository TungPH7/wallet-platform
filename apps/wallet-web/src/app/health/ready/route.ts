import { allTenants } from '../../../tenant/tenants';

export const dynamic = 'force-dynamic';

/** The tenants file could be read, so requests can be answered. */
export function GET(): Response {
  try {
    allTenants();
    return Response.json({ status: 'ok' });
  } catch (error) {
    console.error(error instanceof Error ? error.message : error);
    return Response.json({ status: 'unavailable' }, { status: 503 });
  }
}
