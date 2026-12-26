import { readdirSync, readFileSync } from 'node:fs';
import { Ajv2020 } from 'ajv/dist/2020.js';
import { expect, test } from 'vitest';
import { parse } from 'yaml';

type Tenant = { id: string; host: string; issuer: string; issuerInternalUrl?: string; audience: string };
type TenantsFile = { walletplatform: { tenants: Tenant[] } };
type SampleData = { tenants: { tenantId: string }[] };
type Realm = {
  clients: { clientId: string; protocolMappers?: { config: Record<string, string> }[] }[];
};

const text = (path: string): string => readFileSync(new URL(path, import.meta.url), 'utf8');
const LOCAL = '../tenants/tenants.local.yaml';
const FIXTURES = '../../test-fixtures/two-tenants';
const tenantsFiles = readdirSync(new URL('../tenants/', import.meta.url))
  .filter((name) => /^tenants.*\.yaml$/.test(name))
  .map((name) => `../tenants/${name}`)
  .concat(`${FIXTURES}/tenants.yaml`);
const tenantsOf = (path: string): Tenant[] => (parse(text(path)) as TenantsFile).walletplatform.tenants;

function keycloakPort(): string {
  const port = /^KEYCLOAK_PORT=(\d+)$/m.exec(text('../versions.env'))?.[1];
  if (port === undefined) throw new Error('no KEYCLOAK_PORT in deploy/versions.env');
  return port;
}

test('everyTenantsFileMatchesSchema', () => {
  const validate = new Ajv2020({ allErrors: true }).compile(
    JSON.parse(text('../tenants/tenants.schema.json')) as object,
  );
  expect(tenantsFiles).toContain(LOCAL);
  for (const path of tenantsFiles) {
    expect(validate(parse(text(path))), `${path}: ${JSON.stringify(validate.errors)}`).toBe(true);
  }

  const incomplete = parse(text(LOCAL)) as TenantsFile;
  for (const tenant of incomplete.walletplatform.tenants) delete tenant.issuerInternalUrl;
  expect(validate(incomplete)).toBe(false);
  expect(JSON.stringify(validate.errors)).toContain('issuerInternalUrl');
});

test('everySampleDataFileMatchesSchema', () => {
  const validate = new Ajv2020({ allErrors: true }).compile(
    JSON.parse(text('../tenants/sample-data.schema.json')) as object,
  );
  for (const path of ['../tenants/sample-data.yaml', `${FIXTURES}/sample-data.yaml`]) {
    expect(validate(parse(text(path))), `${path}: ${JSON.stringify(validate.errors)}`).toBe(true);
  }
  expect(validate(parse(text('../tenants/sample-data.yaml').replace('@alpha.test', '@example.com')))).toBe(false);
  const places = validate.errors?.map(({ instancePath }) => instancePath.split('/').slice(1));
  expect(places).toEqual([['tenants', '0', 'users', '0', 'email']]);
});

test('sampleDataTenantsExistInTenantsFile', () => {
  for (const [sampleData, tenants] of [
    ['../tenants/sample-data.yaml', LOCAL],
    [`${FIXTURES}/sample-data.yaml`, `${FIXTURES}/tenants.yaml`],
  ] as const) {
    const sampleTenants = (parse(text(sampleData)) as SampleData).tenants.map(({ tenantId }) => tenantId);
    expect(sampleTenants, sampleData).not.toHaveLength(0);
    expect(tenantsOf(tenants).map(({ id }) => id)).toEqual(expect.arrayContaining(sampleTenants));
  }
});

test('localIssuerUsesConfiguredKeycloakPort', () => {
  for (const { issuer } of tenantsOf(LOCAL)) expect(new URL(issuer).port).toBe(keycloakPort());
});

test('composeKeycloakHostnameIsTheOriginOfTheLocalIssuer', () => {
  const compose = parse(text('../compose/infra.yaml')) as {
    services: { keycloak: { environment: Record<string, string> } };
  };
  const hostname = compose.services.keycloak.environment.KC_HOSTNAME?.replace(
    /\$\{KEYCLOAK_PORT[^}]*\}/,
    keycloakPort(),
  );
  for (const { issuer, host } of tenantsOf(LOCAL)) {
    expect(new URL(issuer).origin).toBe(hostname);
    expect(new URL(issuer).hostname).toBe(host);
  }
});

test('walletWebAudienceMatchesTenantsFiles', () => {
  for (const { id, audience } of tenantsFiles.flatMap(tenantsOf)) {
    const realm = JSON.parse(text(`../keycloak/realms/${id}-realm.json`)) as Realm;
    const mappers = realm.clients.find(({ clientId }) => clientId === 'wallet-web')?.protocolMappers ?? [];
    expect(mappers.map(({ config }) => config['included.custom.audience'])).toContain(audience);
  }
});
