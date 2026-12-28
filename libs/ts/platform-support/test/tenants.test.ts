import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { afterAll, expect, test } from 'vitest';
import { loadTenants, tenantByHost, tenantByIssuer } from '../src/index.js';

const repositoryPath = (path: string): string => fileURLToPath(new URL(`../../../../${path}`, import.meta.url));
const LOCAL = repositoryPath('deploy/tenants/tenants.local.yaml');
const TWO_TENANTS = repositoryPath('test-fixtures/two-tenants/tenants.yaml');

const directory = mkdtempSync(join(tmpdir(), 'wallet-platform-tenants-test-'));
afterAll(() => rmSync(directory, { recursive: true, force: true }));

let files = 0;
function fileWith(content: string): string {
  const file = join(directory, `tenants-${++files}.yaml`);
  writeFileSync(file, content);
  return file;
}
/** A copy of the two-tenant file with one change. */
function edited(from: string | RegExp, to: string): string {
  const text = readFileSync(TWO_TENANTS, 'utf8');
  const changed = text.replace(from, to);
  expect(changed).not.toBe(text);
  return fileWith(changed);
}

test('loadsEveryFieldOfTheTenantsFile', () => {
  const [tenant, ...others] = loadTenants(LOCAL);

  expect(others).toEqual([]);
  // Each value is compared with the line of the file, so a swapped field is found too.
  const lines = readFileSync(LOCAL, 'utf8')
    .split(/\r?\n/)
    .map((line) => line.trim().replace(/^- /, ''))
    .filter((line) => /^\w+: \S/.test(line));
  expect(Object.entries(tenant ?? {}).map(([field, value]) => `${field}: ${value}`)).toEqual(lines);
  expect(lines).toHaveLength(7);
});

test('tenantByHostIgnoresCaseAndPort', () => {
  const tenants = loadTenants(TWO_TENANTS);
  const second = tenants[1]!;

  expect(tenantByHost(tenants, second.host)).toBe(second);
  expect(tenantByHost(tenants, `${second.host.toUpperCase()}:8080`)).toBe(second);
  expect(tenantByHost(tenants, `other.${second.host}`)).toBeUndefined();
  expect(tenantByHost(tenants, '')).toBeUndefined();
  expect(tenantByHost(tenants, undefined)).toBeUndefined();
});

test('tenantByIssuerComparesTheWholeValue', () => {
  const tenants = loadTenants(TWO_TENANTS);
  const second = tenants[1]!;

  expect(tenantByIssuer(tenants, second.issuer)).toBe(second);
  expect(tenantByIssuer(tenants, `${second.issuer}/`)).toBeUndefined();
  expect(tenantByIssuer(tenants, second.issuer.toUpperCase())).toBeUndefined();
  expect(tenantByIssuer(tenants, undefined)).toBeUndefined();
});

test('loadFailsOnInvalidTenantsFile', () => {
  const missing = join(directory, 'missing.yaml');
  expect(() => loadTenants(missing)).toThrow(missing);

  const withoutIssuer = edited(/^ *issuer: .*\r?\n/m, '');
  expect(() => loadTenants(withoutIssuer)).toThrow(`${withoutIssuer}: walletplatform.tenants[0].issuer: `);
});

test.each(['id', 'host', 'displayName', 'issuer', 'issuerInternalUrl', 'audience', 'webClientId'])(
  'loadFailsOnInvalidTenantsFile: %s is empty',
  (field) => {
    const file = edited(new RegExp(`\\b${field}: .*$`, 'm'), `${field}: ''`);
    expect(() => loadTenants(file)).toThrow(`${file}: walletplatform.tenants[0].${field}: `);
  },
);

test.each(['', '[]', 'walletplatform: {tenants: []}', 'walletplatform: {tenants: [x]}', 'a: [', 'a: 1\na: 2'])(
  'loadFailsOnInvalidTenantsFile: content %j',
  (content) => {
    const file = fileWith(content);
    expect(() => loadTenants(file)).toThrow(file);
  },
);

test('loadFailsOnInvalidTenantsFile: two tenants share a value that has to be unique', () => {
  const [first, second] = loadTenants(TWO_TENANTS);

  expect(() => loadTenants(edited(`id: ${second!.id}`, `id: ${first!.id}`))).toThrow('tenants[1].id: ');
  // The letter case makes no difference to a host name.
  const host = first!.host.toUpperCase();
  expect(() => loadTenants(edited(`host: ${second!.host}`, `host: ${host}`))).toThrow('tenants[1].host: ');
  expect(() => loadTenants(edited(`issuer: ${second!.issuer}`, `issuer: ${first!.issuer}`))).toThrow(
    'tenants[1].issuer: ',
  );
});
