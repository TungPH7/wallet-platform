import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { parse } from 'yaml';

const REPOSITORY = fileURLToPath(new URL('../../../', import.meta.url));

/** The text of a file; a relative path starts at the root of the repository. */
export const readRepositoryFile = (path: string): string => readFileSync(resolve(REPOSITORY, path), 'utf8');

/** The value of `name` in a file of NAME=value lines. An error names the variable and the file, never a value. */
export function variableIn(file: string, name: string): string {
  const prefix = `${name}=`;
  const values = readRepositoryFile(file)
    .split(/\r?\n/)
    .filter((line) => line.startsWith(prefix))
    .map((line) => line.slice(prefix.length));
  if (values.length !== 1 || !values[0]) throw new Error(`${file} must give ${name} exactly one value`);
  return values[0];
}

function oneOf<T extends string>(name: string, value: string, allowed: readonly T[]): T {
  const found = allowed.find((candidate) => candidate === value);
  if (found === undefined) throw new Error(`${name} must be one of: ${allowed.join(', ')}`);
  return found;
}

/** `http` and an empty port give http://<host>: the browser uses the default port of the scheme. */
function originOf(scheme: string, host: string, port: string): string {
  if (host.includes(':') || !isOrigin(`${scheme}://${host}`)) throw new Error(`E2E_BASE_HOST must be a host name`);
  if (port === '') return `${scheme}://${host}`;
  const origin = `${scheme}://${host}:${port}`;
  if (!isOrigin(origin)) throw new Error(`E2E_PORT must be a port number or empty`);
  return origin;
}

/** Whether the text is http(s)://<host>[:<port>] and nothing more. */
function isOrigin(text: string): boolean {
  return /^https?:\/\/[a-z0-9-]+(\.[a-z0-9-]+)*(:\d+)?$/i.test(text) && URL.canParse(text);
}

function originIn(name: string, value: string): string {
  if (!isOrigin(value)) throw new Error(`${name} must be http(s)://<host>[:<port>]`);
  return value;
}

/** Fails when the file cannot be read, and names its path. What is in it is read by `passwordOf`. */
function readableFile(name: string, path: string): string {
  try {
    readRepositoryFile(path);
  } catch (cause) {
    throw new Error(`${name}: cannot read the file "${path}"; "slice.sh up" writes the one of the local slice`, {
      cause,
    });
  }
  return path;
}

const VERSIONS_FILE = 'deploy/versions.env';
const TENANTS_FILE = 'deploy/tenants/tenants.local.yaml';

/** The host of the tenant that the local slice runs with. */
function localHost(): string {
  const file = parse(readRepositoryFile(TENANTS_FILE)) as { walletplatform: { tenants: { host: string }[] } };
  const [tenant] = file.walletplatform.tenants;
  if (!tenant) throw new Error(`${TENANTS_FILE} has no tenant`);
  return tenant.host;
}

const { env } = process;
// `??` and not `||`: an empty E2E_PORT is a choice, the default port of the scheme.
const host = (env.E2E_BASE_HOST ?? localHost()).toLowerCase();

/**
 * Where the scenarios run and with what. Every value comes from an E2E_* variable; the default is the local slice.
 * The variables are described in README.md. A value of the wrong form throws here, so before the first scenario.
 * The error names the variable and does not repeat the value: an address can carry a password, and the error is
 * in the log of CI. Only the path of the credentials file is repeated, which is a place and not a secret.
 */
export const settings = {
  /** The origin of the wallet application. */
  webOrigin: originOf(
    oneOf('E2E_SCHEME', env.E2E_SCHEME ?? 'http', ['http', 'https']),
    host,
    env.E2E_PORT ?? variableIn(VERSIONS_FILE, 'WALLET_WEB_PORT'),
  ),
  /** The tenant under test. Its id is the first label of its host in every environment (decision 0016). */
  tenantId: host.split('.')[0]!,
  /** The public address of the API gateway. */
  gatewayUrl: originIn(
    'E2E_GATEWAY_URL',
    env.E2E_GATEWAY_URL ?? `http://${localHost()}:${variableIn(VERSIONS_FILE, 'API_GATEWAY_PORT')}`,
  ),
  /** The file with the generated passwords. */
  credentialsFile: readableFile('E2E_CREDENTIALS_FILE', env.E2E_CREDENTIALS_FILE ?? 'deploy/compose/.env.local'),
  /** Whether the environment runs the observability stack that the @observability scenarios need. */
  observability: oneOf('E2E_OBSERVABILITY', env.E2E_OBSERVABILITY ?? 'on', ['on', 'off']),
};
