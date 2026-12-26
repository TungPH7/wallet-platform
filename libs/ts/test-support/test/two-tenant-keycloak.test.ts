import { readFileSync } from 'node:fs';
import { afterAll, beforeAll, expect, test } from 'vitest';
import { parse } from 'yaml';
import { KEYCLOAK_HOOK_TIMEOUT_MS, startTwoTenantKeycloak, type TwoTenantKeycloak } from '../src/index';

type Claims = { iss: string; sub: string; aud?: string | string[]; exp: number; name?: string };
type Tenant = { id: string; issuer: string; issuerInternalUrl: string; audience: string };
type Sample = { tenantId: string; users: { id: string; username: string; displayName: string }[] };

let keycloak: TwoTenantKeycloak;
let tenants: Tenant[];
const samples = (
  parse(readFileSync(new URL('../../../../test-fixtures/two-tenants/sample-data.yaml', import.meta.url), 'utf8')) as {
    tenants: Sample[];
  }
).tenants;

beforeAll(async () => {
  keycloak = await startTwoTenantKeycloak({ withUsers: true });
  tenants = (parse(readFileSync(keycloak.tenantsFile, 'utf8')) as { walletplatform: { tenants: Tenant[] } })
    .walletplatform.tenants;
}, KEYCLOAK_HOOK_TIMEOUT_MS);

afterAll(async () => {
  await keycloak?.stop();
}, KEYCLOAK_HOOK_TIMEOUT_MS);

const claimsOf = (token: string): Claims =>
  JSON.parse(Buffer.from(token.split('.')[1] ?? '', 'base64url').toString('utf8')) as Claims;
const audiencesOf = ({ aud }: Claims): string[] => [aud ?? []].flat();

function tenant(id: string): Tenant {
  const found = tenants.find((candidate) => candidate.id === id);
  if (found === undefined) throw new Error(`no tenant ${id} in ${keycloak.tenantsFile}`);
  return found;
}

test('twoTenantKeycloakIssuesTokens', async () => {
  for (const id of ['alpha', 'beta']) {
    const claims = claimsOf(await keycloak.tokenFor(id, 'an'));
    const user = samples.find(({ tenantId }) => tenantId === id)?.users.find(({ username }) => username === 'an');
    expect(claims.iss).toBe(tenant(id).issuer);
    expect(claims.sub).toBe(user?.id);
    expect(claims.name).toBe(user?.displayName);
    expect(audiencesOf(claims)).toContain(tenant(id).audience);
    expect(claims.exp * 1000).toBeGreaterThan(Date.now());
  }
  expect(claimsOf(await keycloak.tokenFor('alpha', 'an')).sub).not.toBe(
    claimsOf(await keycloak.tokenFor('beta', 'an')).sub,
  );
});

test('twoTenantKeycloakIssuesInvalidVariants', async () => {
  const expired = claimsOf(await keycloak.tokenFor('alpha', 'an', 'expired'));
  expect(expired.exp * 1000).toBeLessThanOrEqual(Date.now());
  // Expiry is the only thing wrong with it.
  expect(expired.iss).toBe(tenant('alpha').issuer);
  expect(audiencesOf(expired)).toContain(tenant('alpha').audience);

  const noAudience = claimsOf(await keycloak.tokenFor('alpha', 'an', 'no-audience'));
  expect(audiencesOf(noAudience)).not.toContain(tenant('alpha').audience);
  expect(noAudience.iss).toBe(tenant('alpha').issuer);

  const untrusted = claimsOf(await keycloak.untrustedIssuerToken());
  expect(tenants.map(({ issuer }) => issuer)).not.toContain(untrusted.iss);
  expect(audiencesOf(untrusted)).toContain(tenant('alpha').audience);
});
