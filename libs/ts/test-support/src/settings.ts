/** Reads a limit in milliseconds from the environment, so that a slow machine can raise it without a code change. */
function milliseconds(name: string, fallback: number): number {
  const text = process.env[name];
  if (text === undefined || text === '') return fallback;
  if (!/^[1-9]\d*$/.test(text)) throw new Error(`${name} must be a whole number of milliseconds, got "${text}"`);
  return Number(text);
}

/** How long Docker may take to answer before the tests report it as unreachable. */
export const DOCKER_ANSWER_TIMEOUT_MS = milliseconds('TEST_DOCKER_ANSWER_TIMEOUT_MS', 20_000);
/** Allowance for downloading the images, which happens on the first run and on every CI run. */
export const IMAGE_PULL_TIMEOUT_MS = milliseconds('TEST_IMAGE_PULL_TIMEOUT_MS', 300_000);
/** Allowance for a contract test: when the plugin is not on the disk, Pact downloads it inside the test. */
export const PACT_PLUGIN_DOWNLOAD_TIMEOUT_MS = milliseconds('TEST_PACT_PLUGIN_DOWNLOAD_TIMEOUT_MS', 120_000);
/** How long Keycloak may take from container start until it reports ready. */
export const KEYCLOAK_START_TIMEOUT_MS = milliseconds('TEST_KEYCLOAK_START_TIMEOUT_MS', 180_000);
/** For the hook that calls startTwoTenantKeycloak: the sum of the limits above. */
export const KEYCLOAK_HOOK_TIMEOUT_MS = DOCKER_ANSWER_TIMEOUT_MS + IMAGE_PULL_TIMEOUT_MS + KEYCLOAK_START_TIMEOUT_MS;
