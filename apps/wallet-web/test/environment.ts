import { randomBytes } from 'node:crypto';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { loadTenants, type TenantConfig } from '@wallet-platform/platform-support';

const TENANTS_FIXTURE = fileURLToPath(new URL('../../../test-fixtures/two-tenants/tenants.yaml', import.meta.url));

/** The two tenants of test-fixtures/. */
export const fixtureTenants = (): [TenantConfig, TenantConfig] => {
  const [first, second] = loadTenants(TENANTS_FIXTURE);
  return [first!, second!];
};

export const randomSecret = (): string => randomBytes(24).toString('base64url');

export interface TestEnvironment {
  variables: Record<string, string>;
  remove(): void;
}

/** The variables of the application, with a tenants file of its own and secrets made for this run. */
export function testEnvironment(tenants: TenantConfig[], gatewayUrl: string): TestEnvironment {
  const directory = mkdtempSync(join(tmpdir(), 'wallet-web-'));
  const tenantsFile = join(directory, 'tenants.yaml');
  writeFileSync(tenantsFile, JSON.stringify({ walletplatform: { tenants } })); // JSON is YAML too
  return {
    variables: {
      WALLET_WEB_GATEWAY_URL: gatewayUrl,
      WALLETPLATFORM_TENANTS_FILE: tenantsFile,
      WALLET_WEB_PUBLIC_SCHEME: 'http',
      WALLET_WEB_PUBLIC_PORT: '13579',
      WALLET_WEB_CLIENT_SECRET: randomSecret(),
      WALLET_WEB_SESSION_SECRET: randomSecret(),
    },
    remove: () => rmSync(directory, { recursive: true, force: true }),
  };
}
