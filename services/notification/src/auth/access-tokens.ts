import { type TenantConfig, tenantByIssuer } from '@wallet-platform/platform-support';
import { createRemoteJWKSet, decodeJwt, errors, type JWTPayload, type JWTVerifyGetKey, jwtVerify } from 'jose';

/** Who calls: the user `subject` of the tenant `tenantId`, both from the access token. */
export interface Caller {
  readonly tenantId: string;
  readonly subject: string;
}

/** The token is not good. The message is for the log and holds nothing of the token. */
export class InvalidTokenError extends Error {
  override readonly name = 'InvalidTokenError';
}

/** The token may be good: the keys that would tell could not be loaded. */
export class KeysNotLoadedError extends Error {
  override readonly name = 'KeysNotLoadedError';

  constructor(
    tenantId: string,
    readonly timedOut: boolean,
    cause: unknown,
  ) {
    // fetch only says "fetch failed"; its cause says why.
    const { message: reason } = (
      cause instanceof TypeError && cause.cause instanceof Error ? cause.cause : cause
    ) as Error;
    super(`cannot load the keys of tenant ${tenantId}: ${reason}`, { cause });
  }
}

/** Where Keycloak serves the keys of a realm, below the address of the realm. */
const KEYS_PATH = '/protocol/openid-connect/certs';
/** What Keycloak signs with by default. A fixed list keeps a token from choosing. */
const ALGORITHMS = ['RS256'];
/** The `typ` claim that Keycloak gives an access token; an ID token has `ID`. */
const ACCESS_TOKEN = 'Bearer';

// The defaults of libs/java/platform-support (decision 0031), where they can be configured.
const KEY_CACHE_MS = 5 * 60 * 1000;
/** Anyone can send a token that names a key nobody has, so new keys are asked for only this often. */
const KEY_REFRESH_INTERVAL_MS = 10 * 1000;
const CLOCK_SKEW_SECONDS = 5;

/**
 * Checks access tokens by the rules of decision 0031. Every address and every expected value comes from the tenants
 * file, none from the token.
 */
export class AccessTokens {
  private readonly keysByTenant: ReadonlyMap<TenantConfig, JWTVerifyGetKey>;

  /** Calls nobody. The keys of a tenant are loaded when its first token comes. */
  constructor(
    private readonly tenants: readonly TenantConfig[],
    keyFetchTimeoutMs: number,
  ) {
    this.keysByTenant = new Map(tenants.map((tenant) => [tenant, keysOf(tenant, keyFetchTimeoutMs)]));
  }

  /** The caller that the token names. Fails with an InvalidTokenError or a KeysNotLoadedError. */
  async callerOf(token: string): Promise<Caller> {
    try {
      // Not checked yet: the issuer only selects the tenant that the token is then checked against.
      const { iss } = decodeJwt(token);
      const tenant = tenantByIssuer(this.tenants, iss);
      const keys = tenant && this.keysByTenant.get(tenant);
      if (!keys) throw new InvalidTokenError('the issuer is no tenant');

      const { payload, protectedHeader } = await jwtVerify(token, keys, {
        algorithms: ALGORITHMS,
        issuer: tenant.issuer,
        audience: tenant.audience,
        requiredClaims: ['exp'],
        clockTolerance: CLOCK_SKEW_SECONDS,
      });
      if (!isTypeOfJwt(protectedHeader.typ)) throw new InvalidTokenError('the header names another type');
      return { tenantId: tenant.id, subject: subjectOf(payload) };
    } catch (error) {
      // Not the message: it can repeat names from the header of a token that nobody signed.
      if (error instanceof errors.JOSEError) throw new InvalidTokenError(error.code);
      throw error;
    }
  }
}

/**
 * The `typ` of the header is `JWT` or absent, as JwtTypeValidator of Spring Security wants it; the two only differ in
 * what counts as white space. The option `typ` of jwtVerify would refuse a token without one.
 */
function isTypeOfJwt(typ: unknown): boolean {
  const type = typ ?? '';
  return typeof type === 'string' && (type.trim() === '' || type.toUpperCase() === 'JWT');
}

function subjectOf(payload: JWTPayload): string {
  if (payload['typ'] !== ACCESS_TOKEN) throw new InvalidTokenError('not an access token');
  // A token that is bound to a key of its client needs a proof of that key, which no one checks.
  if (payload['cnf'] !== undefined) throw new InvalidTokenError('the token is bound to a key');
  const subject: unknown = payload.sub;
  if (typeof subject !== 'string' || subject.trim() === '') throw new InvalidTokenError('the token names no subject');
  return subject;
}

/**
 * The keys of a tenant. The library makes one call at a time, which all requests wait for, follows no redirect, and
 * does not remember a call that failed.
 */
function keysOf(tenant: TenantConfig, timeoutDuration: number): JWTVerifyGetKey {
  const keys = createRemoteJWKSet(new URL(tenant.issuerInternalUrl + KEYS_PATH), {
    timeoutDuration,
    cacheMaxAge: KEY_CACHE_MS,
    cooldownDuration: KEY_REFRESH_INTERVAL_MS,
  });
  return async (header, token) => {
    try {
      return await keys(header, token);
    } catch (error) {
      // The keys are there, and none of them, or more than one, fits: that is about the token.
      if (error instanceof errors.JWKSNoMatchingKey || error instanceof errors.JWKSMultipleMatchingKeys) throw error;
      throw new KeysNotLoadedError(tenant.id, error instanceof errors.JWKSTimeout, error);
    }
  };
}
