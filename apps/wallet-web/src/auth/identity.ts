import 'server-only';
import type { Locale, TenantConfig } from '@wallet-platform/platform-support';
import * as oidc from 'openid-client';
import { publicOrigin, readConfig, type WalletWebConfig } from '../config';
import { CALLBACK_PATH } from './paths';
import type { StoredSession } from './session-store';

/** What has to survive between the start of a login and the return from Keycloak. */
export interface SignInAttempt {
  state: string;
  nonce: string;
  codeVerifier: string;
  returnTo: string;
  /** In milliseconds since 1970. */
  startedAt: number;
}

type TokenSet = Pick<StoredSession, 'accessToken' | 'expiresAt' | 'refreshToken' | 'endsAt'>;

/** Keycloak did not give what was asked for. The code is one of the error catalog. */
export class IdentityError extends Error {
  constructor(
    readonly code: 'UNAUTHENTICATED' | 'DEPENDENCY_TIMEOUT' | 'UPSTREAM_UNAVAILABLE',
    options?: ErrorOptions,
  ) {
    super(code, options);
  }
}

const clients = new Map<string, oidc.Configuration>();

/**
 * The client of a tenant. The browser goes to the issuer, and this server calls Keycloak at its internal address, so
 * the addresses are given here: discovery would return one set for both.
 */
function clientOf(tenant: TenantConfig, config: WalletWebConfig): oidc.Configuration {
  const key = JSON.stringify([tenant, config.clientSecret, config.identityTimeoutMs]);
  const known = clients.get(key);
  if (known) return known;

  const endpoint = (base: string, name: string): string => `${base}/protocol/openid-connect/${name}`;
  const client = new oidc.Configuration(
    {
      issuer: tenant.issuer,
      authorization_endpoint: endpoint(tenant.issuer, 'auth'),
      token_endpoint: endpoint(tenant.issuerInternalUrl, 'token'),
      jwks_uri: endpoint(tenant.issuerInternalUrl, 'certs'),
      revocation_endpoint: endpoint(tenant.issuerInternalUrl, 'revoke'),
      authorization_response_iss_parameter_supported: true,
    },
    tenant.webClientId,
    config.clientSecret,
  );
  client.timeout = config.identityTimeoutMs / 1000;
  // The way to the token endpoint need not be encrypted, so the signature of the ID token is checked as well.
  oidc.enableNonRepudiationChecks(client);
  if (tenant.issuerInternalUrl.startsWith('http:')) oidc.allowInsecureRequests(client);
  clients.set(key, client);
  return client;
}

export async function startSignIn(
  tenant: TenantConfig,
  returnTo: string,
  locale: Locale,
): Promise<{ url: URL; attempt: SignInAttempt }> {
  const config = readConfig();
  const attempt = {
    state: oidc.randomState(),
    nonce: oidc.randomNonce(),
    codeVerifier: oidc.randomPKCECodeVerifier(),
    returnTo,
    startedAt: Date.now(),
  };
  const url = oidc.buildAuthorizationUrl(clientOf(tenant, config), {
    redirect_uri: publicOrigin(config, tenant) + CALLBACK_PATH,
    scope: 'openid profile',
    state: attempt.state,
    nonce: attempt.nonce,
    code_challenge: await oidc.calculatePKCECodeChallenge(attempt.codeVerifier),
    code_challenge_method: 'S256',
    ui_locales: locale,
  });
  return { url, attempt };
}

/** Exchanges the code that Keycloak has sent with the browser. `search` is the query of that request. */
export async function completeSignIn(
  tenant: TenantConfig,
  search: string,
  attempt: SignInAttempt,
): Promise<StoredSession> {
  const config = readConfig();
  const address = new URL(publicOrigin(config, tenant) + CALLBACK_PATH + search);
  const tokens = await withinLimit(config, () =>
    oidc.authorizationCodeGrant(clientOf(tenant, config), address, {
      expectedState: attempt.state,
      expectedNonce: attempt.nonce,
      pkceCodeVerifier: attempt.codeVerifier,
      idTokenExpected: true,
    }),
  );
  const claims = tokens.claims();
  if (!claims) throw new IdentityError('UPSTREAM_UNAVAILABLE');
  const displayName = typeof claims.name === 'string' ? claims.name : claims.sub;
  return { tenantId: tenant.id, subject: claims.sub, displayName, ...tokenSet(tokens) };
}

export async function refresh(tenant: TenantConfig, session: StoredSession): Promise<TokenSet> {
  const config = readConfig();
  const tokens = await withinLimit(config, () =>
    oidc.refreshTokenGrant(clientOf(tenant, config), session.refreshToken),
  );
  return tokenSet(tokens, session);
}

/**
 * Ends the session in Keycloak, from here: the address of its logout page would carry an ID token through the browser.
 * Keycloak ends the session of the user together with the refresh token of the last client in it (decision 0034).
 */
export async function endIdentitySession(tenant: TenantConfig, session: StoredSession): Promise<void> {
  const config = readConfig();
  await withinLimit(config, () =>
    oidc.tokenRevocation(clientOf(tenant, config), session.refreshToken, { token_type_hint: 'refresh_token' }),
  );
}

function tokenSet(tokens: oidc.TokenEndpointResponse, previous?: StoredSession): TokenSet {
  const refreshToken = tokens.refresh_token ?? previous?.refreshToken;
  const { expires_in: seconds, refresh_expires_in: refreshSeconds } = tokens;
  if (!refreshToken || !seconds || typeof refreshSeconds !== 'number') {
    throw new IdentityError('UPSTREAM_UNAVAILABLE', { cause: new Error('the token response is not complete') });
  }
  const now = Date.now();
  return {
    accessToken: tokens.access_token,
    expiresAt: now + seconds * 1000,
    refreshToken,
    endsAt: now + refreshSeconds * 1000,
  };
}

/** One limit for the whole exchange, which can be two calls: for the tokens and for the keys. */
async function withinLimit<T>(config: WalletWebConfig, exchange: () => Promise<T>): Promise<T> {
  let timer: NodeJS.Timeout | undefined;
  const limit = new Promise<never>((_, reject) => {
    timer = setTimeout(() => reject(new IdentityError('DEPENDENCY_TIMEOUT')), config.identityTimeoutMs);
  });
  try {
    return await Promise.race([exchange(), limit]);
  } catch (error) {
    throw identityError(error);
  } finally {
    clearTimeout(timer);
  }
}

function identityError(cause: unknown): IdentityError {
  if (cause instanceof IdentityError) return cause;
  if (cause instanceof oidc.ClientError && cause.code === 'OAUTH_TIMEOUT') {
    return new IdentityError('DEPENDENCY_TIMEOUT', { cause });
  }
  const refused =
    (cause instanceof oidc.AuthorizationResponseError && cause.error === 'access_denied') ||
    (cause instanceof oidc.ResponseBodyError && cause.error === 'invalid_grant');
  return new IdentityError(refused ? 'UNAUTHENTICATED' : 'UPSTREAM_UNAVAILABLE', { cause });
}

/** RFC 6749 sections 4.1.2.1 and 5.2, RFC 7009 section 2.2.1, OpenID Connect Core 1.0 section 3.1.2.6. */
const KNOWN_ERRORS = new Set([
  'invalid_request',
  'unauthorized_client',
  'access_denied',
  'unsupported_response_type',
  'invalid_scope',
  'server_error',
  'temporarily_unavailable',
  'invalid_client',
  'invalid_grant',
  'unsupported_grant_type',
  'unsupported_token_type',
  'interaction_required',
  'login_required',
  'account_selection_required',
  'consent_required',
  'invalid_request_uri',
  'invalid_request_object',
  'request_not_supported',
  'request_uri_not_supported',
  'registration_not_supported',
]);

/** Writes why Keycloak was of no help. Never the error itself: it holds the answer, tokens included. */
export function logIdentityError({ code, cause }: IdentityError): void {
  if (code === 'UNAUTHENTICATED') return;
  let reason = '';
  if (cause instanceof oidc.AuthorizationResponseError || cause instanceof oidc.ResponseBodyError) {
    // Whoever writes the address of the callback chooses this text, so only a word of the specifications is repeated.
    reason = `: error ${KNOWN_ERRORS.has(cause.error) ? cause.error : 'of an unknown kind'}`;
  } else if (cause instanceof Error) {
    reason = `: ${cause.message}`;
  }
  console.warn(`Keycloak: ${code}${reason}`);
}
