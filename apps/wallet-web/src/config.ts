import type { TenantConfig } from '@wallet-platform/platform-support';

/** Everything that differs between environments. README.md describes the variables. */
export interface WalletWebConfig {
  gatewayUrl: string;
  gatewayTimeoutMs: number;
  identityTimeoutMs: number;
  signInTimeoutMs: number;
  tenantsFile: string;
  publicScheme: string;
  /** Empty for the default port of the scheme. */
  publicPort: string;
  clientSecret: string;
  sessionSecret: string;
}

/** iron-session refuses a shorter one (https://github.com/vvo/iron-session). */
const SESSION_SECRET_LENGTH = 32;

/** Reads the configuration. Fails with one message that names every variable that is missing or wrong. */
export function readConfig(env: Readonly<Record<string, string | undefined>> = process.env): WalletWebConfig {
  const problems: string[] = [];

  const optional = (name: string): string => env[name]?.trim() ?? '';
  const text = (name: string): string => {
    const value = optional(name);
    if (value === '') problems.push(`${name} is not set`);
    return value;
  };
  const milliseconds = (name: string, fallback: number): number => {
    const value = optional(name);
    if (value === '') return fallback;
    if (!/^[1-9]\d{0,8}$/.test(value)) problems.push(`${name} must be a whole number from 1 to 999999999`);
    return Number(value);
  };

  const config: WalletWebConfig = {
    gatewayUrl: text('WALLET_WEB_GATEWAY_URL'),
    gatewayTimeoutMs: milliseconds('WALLET_WEB_GATEWAY_TIMEOUT_MS', 5000),
    identityTimeoutMs: milliseconds('WALLET_WEB_IDENTITY_TIMEOUT_MS', 2000),
    // The login timeout of a realm that does not set one (accessCodeLifespanLogin), 30 minutes.
    signInTimeoutMs: milliseconds('WALLET_WEB_SIGN_IN_TIMEOUT_MS', 1_800_000),
    tenantsFile: text('WALLETPLATFORM_TENANTS_FILE'),
    publicScheme: text('WALLET_WEB_PUBLIC_SCHEME'),
    publicPort: optional('WALLET_WEB_PUBLIC_PORT'),
    clientSecret: text('WALLET_WEB_CLIENT_SECRET'),
    sessionSecret: text('WALLET_WEB_SESSION_SECRET'),
  };
  if (config.gatewayUrl !== '' && !/^https?:\/\/[^/]/.test(config.gatewayUrl)) {
    problems.push('WALLET_WEB_GATEWAY_URL must be an http or https address');
  }
  if (config.publicScheme !== '' && !/^https?$/.test(config.publicScheme)) {
    problems.push('WALLET_WEB_PUBLIC_SCHEME must be http or https');
  }
  if (config.publicPort !== '' && !(/^[1-9]\d{0,4}$/.test(config.publicPort) && Number(config.publicPort) <= 65535)) {
    problems.push('WALLET_WEB_PUBLIC_PORT must be empty or a port number');
  }
  if (config.sessionSecret !== '' && config.sessionSecret.length < SESSION_SECRET_LENGTH) {
    problems.push(`WALLET_WEB_SESSION_SECRET must have at least ${SESSION_SECRET_LENGTH} characters`);
  }
  if (problems.length > 0) throw new Error(`invalid configuration: ${problems.join('; ')}`);
  return config;
}

/** The origin under which browsers reach the application of a tenant, written the way browsers write it. */
export function publicOrigin({ publicScheme, publicPort }: WalletWebConfig, tenant: TenantConfig): string {
  return new URL(`${publicScheme}://${tenant.host}${publicPort === '' ? '' : `:${publicPort}`}`).origin;
}
