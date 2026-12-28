import { readFileSync } from 'node:fs';
import { parse } from 'yaml';

/** One tenant of this environment, as deploy/tenants/tenants.schema.json describes it. */
export interface TenantConfig {
  readonly id: string;
  readonly host: string;
  readonly displayName: string;
  /** The `iss` claim of the tenant's tokens. */
  readonly issuer: string;
  /** Where services reach that issuer. It can differ from the address that browsers use. */
  readonly issuerInternalUrl: string;
  readonly audience: string;
  readonly webClientId: string;
}

/** Reads the tenants file. A file that is missing or incomplete throws an error naming the file and the field. */
export function loadTenants(filePath: string): TenantConfig[] {
  const invalid = (field: string, reason: string, cause?: unknown): Error =>
    new Error(`${filePath}: ${field}: ${reason}`, { cause });

  let content: unknown;
  try {
    // The parser refuses a key that is written twice.
    content = parse(readFileSync(filePath, 'utf8'));
  } catch (error) {
    throw invalid('cannot read the file', error instanceof Error ? error.message : String(error), error);
  }

  const list = property(property(content, 'walletplatform'), 'tenants');
  if (!Array.isArray(list) || list.length === 0) {
    throw invalid('walletplatform.tenants', 'must be a list with at least one tenant');
  }

  const seen = new Set<string>();
  return list.map((node: unknown, index) => {
    const path = (field: string): string => `walletplatform.tenants[${index}].${field}`;
    const text = (field: keyof TenantConfig): string => {
      const value = property(node, field);
      if (typeof value !== 'string' || value.trim() === '') {
        throw invalid(path(field), 'must be a text that is not empty');
      }
      return value;
    };
    const unique = (field: keyof TenantConfig, value: string): void => {
      const key = `${field} ${value}`;
      if (seen.has(key)) {
        throw invalid(path(field), `another tenant has the same ${field}`);
      }
      seen.add(key);
    };

    const tenant: TenantConfig = {
      id: text('id'),
      host: text('host'),
      displayName: text('displayName'),
      issuer: text('issuer'),
      issuerInternalUrl: text('issuerInternalUrl'),
      audience: text('audience'),
      webClientId: text('webClientId'),
    };
    unique('id', tenant.id);
    unique('host', normalizeHost(tenant.host));
    unique('issuer', tenant.issuer);
    return tenant;
  });
}

/** Finds a tenant by the value of a Host header: ignores letter case and the port. */
export function tenantByHost(tenants: readonly TenantConfig[], host: string | undefined): TenantConfig | undefined {
  return host === undefined ? undefined : tenants.find((tenant) => normalizeHost(tenant.host) === normalizeHost(host));
}

/** Finds a tenant by the `iss` claim of a token, compared character by character. */
export function tenantByIssuer(tenants: readonly TenantConfig[], issuer: string | undefined): TenantConfig | undefined {
  return tenants.find((tenant) => tenant.issuer === issuer);
}

function normalizeHost(host: string): string {
  return host.replace(/:\d*$/, '').toLowerCase();
}

function property(node: unknown, name: string): unknown {
  return typeof node === 'object' && node !== null ? (node as Record<string, unknown>)[name] : undefined;
}
