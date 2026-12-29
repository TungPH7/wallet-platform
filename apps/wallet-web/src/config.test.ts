import { expect, test } from 'vitest';
import { fixtureTenants, randomSecret } from '../test/environment';
import { publicOrigin, readConfig } from './config';

const complete = (): Record<string, string> => ({
  WALLET_WEB_GATEWAY_URL: 'http://gateway.test:8080',
  WALLETPLATFORM_TENANTS_FILE: 'tenants.yaml',
  WALLET_WEB_PUBLIC_SCHEME: 'https',
  WALLET_WEB_PUBLIC_PORT: '',
  WALLET_WEB_CLIENT_SECRET: randomSecret(),
  WALLET_WEB_SESSION_SECRET: randomSecret(),
});

test('theLimitsHaveDefaults', () => {
  expect(readConfig(complete())).toMatchObject({
    gatewayTimeoutMs: 5000,
    identityTimeoutMs: 2000,
    signInTimeoutMs: 1_800_000,
  });
});

test('everyProblemIsNamedAndNoValueIsPrinted', () => {
  const wrong = {
    WALLET_WEB_GATEWAY_URL: 'gateway',
    WALLET_WEB_PUBLIC_SCHEME: 'ftp',
    WALLET_WEB_PUBLIC_PORT: '99999',
    WALLET_WEB_SESSION_SECRET: 'too-short',
    WALLET_WEB_GATEWAY_TIMEOUT_MS: '1.5',
  };

  const read = (): unknown => readConfig(wrong);

  for (const name of [...Object.keys(wrong), 'WALLETPLATFORM_TENANTS_FILE', 'WALLET_WEB_CLIENT_SECRET']) {
    expect(read).toThrow(name);
  }
  expect(read).not.toThrow('too-short');
});

test('theOriginOmitsOnlyTheDefaultPort', () => {
  const [tenant] = fixtureTenants();
  const origin = (scheme: string, port: string): string =>
    publicOrigin(readConfig({ ...complete(), WALLET_WEB_PUBLIC_SCHEME: scheme, WALLET_WEB_PUBLIC_PORT: port }), tenant);

  expect(origin('https', '')).toBe(`https://${tenant.host}`);
  expect(origin('https', '443')).toBe(`https://${tenant.host}`);
  expect(origin('http', '80')).toBe(`http://${tenant.host}`);
  expect(origin('http', '8080')).toBe(`http://${tenant.host}:8080`);
});
