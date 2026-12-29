import { loadTenants, type TenantConfig, tenantByHost } from '@wallet-platform/platform-support';
import { readConfig } from '../config';

const files = new Map<string, TenantConfig[]>();

/** The tenants of this environment. The file is read once; a file that could not be read is tried again. */
export function allTenants(): TenantConfig[] {
  const { tenantsFile } = readConfig();
  let tenants = files.get(tenantsFile);
  if (tenants === undefined) {
    tenants = loadTenants(tenantsFile);
    files.set(tenantsFile, tenants);
  }
  return tenants;
}

/** The tenant that a request is for. There is no default: an address that belongs to no tenant has none. */
export function tenantOf(headers: Headers): TenantConfig | undefined {
  return tenantByHost(allTenants(), headers.get('host') ?? undefined);
}
