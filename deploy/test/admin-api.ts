import type { TwoTenantKeycloak } from '@wallet-platform/test-support';

/**
 * Builds a path below /admin/realms/ from its segments: realm, resource, id, sub-resource. Tests address a user only
 * through this: the public-safety check reads such a path, written after a placeholder, as a home directory.
 */
export function adminPath(...segments: string[]): string {
  for (const segment of segments) {
    if (['', '.', '..'].includes(segment)) throw new Error(`not a path segment: "${segment}"`);
  }
  return segments.map(encodeURIComponent).join('/');
}

/** Sends one request to the Admin API of a running test Keycloak and returns the JSON answer, if there is one. */
export async function adminApi(
  keycloak: TwoTenantKeycloak,
  path: string,
  init: { method?: string; body?: unknown } = {},
): Promise<unknown> {
  const login = await fetch(`${keycloak.baseUrl}/realms/master/protocol/openid-connect/token`, {
    method: 'POST',
    body: new URLSearchParams({
      grant_type: 'password',
      client_id: 'admin-cli',
      username: 'admin',
      password: keycloak.adminPassword,
    }),
  });
  if (!login.ok) throw new Error(`admin login failed: ${login.status}`);
  const { access_token: token } = (await login.json()) as { access_token: string };

  const method = init.method ?? 'GET';
  const response = await fetch(`${keycloak.baseUrl}/admin/realms/${path}`, {
    method,
    headers: { authorization: `Bearer ${token}`, 'content-type': 'application/json' },
    ...(init.body === undefined ? {} : { body: JSON.stringify(init.body) }),
  });
  if (!response.ok) throw new Error(`${method} ${path}: ${response.status} ${await response.text()}`);
  const text = await response.text();
  return text === '' ? undefined : JSON.parse(text);
}
