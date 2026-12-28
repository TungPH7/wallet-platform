import { createServer, type RequestListener, type Server } from 'node:http';
import type { AddressInfo } from 'node:net';
import type { TenantConfig } from '@wallet-platform/platform-support';
import { type CryptoKey, exportJWK, generateKeyPair, type JWK, type JWTHeaderParameters, SignJWT } from 'jose';

export interface SigningKey {
  id: string;
  privateKey: CryptoKey;
  publicJwk: JWK;
}

export async function newKey(): Promise<SigningKey> {
  const { privateKey, publicKey } = await generateKeyPair('RS256', { extractable: true });
  const id = crypto.randomUUID();
  return { id, privateKey, publicJwk: { ...(await exportJWK(publicKey)), kid: id, alg: 'RS256', use: 'sig' } };
}

/**
 * Two tenants whose issuer signs anything, and which counts the calls it gets. Keycloak gives no token that is wrong
 * in just one way. Every key is made when the test runs. FakeIssuer of libs/java/test-support is its model.
 */
export class FakeIssuer {
  /** The path of each request, in order. */
  readonly calls: string[] = [];
  /** Answers in place of the issuer while it is set. */
  handler: RequestListener | undefined;

  private constructor(
    private readonly server: Server,
    readonly origin: string,
    readonly first: TenantConfig,
    readonly second: TenantConfig,
    private readonly keys: Map<TenantConfig, SigningKey[]>,
  ) {}

  static async start(): Promise<FakeIssuer> {
    const server = createServer((request, response) => {
      issuer.calls.push(request.url ?? '');
      (issuer.handler ?? issuer.sendKeys)(request, response);
    });
    await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
    const { port } = server.address() as AddressInfo;
    const origin = `http://127.0.0.1:${port}`;
    const tenant = (id: string): TenantConfig => ({
      id,
      host: `${id}.test`,
      displayName: id,
      // Never called: only the internal address leads to the server.
      issuer: `http://issuer.invalid/realms/${id}`,
      issuerInternalUrl: `${origin}/realms/${id}`,
      audience: 'api',
      webClientId: 'web',
    });
    const [first, second] = [tenant('first'), tenant('second')];
    const keys = new Map([
      [first, [await newKey()]],
      [second, [await newKey()]],
    ]);
    const issuer = new FakeIssuer(server, origin, first, second, keys);
    return issuer;
  }

  static keysPath(tenant: TenantConfig): string {
    return `/realms/${tenant.id}/protocol/openid-connect/certs`;
  }

  readonly sendKeys: RequestListener = (request, response) => {
    const tenant = [this.first, this.second].find((candidate) => FakeIssuer.keysPath(candidate) === request.url);
    if (!tenant) {
      response.writeHead(404).end();
      return;
    }
    const body = JSON.stringify({ keys: this.keys.get(tenant)?.map(({ publicJwk }) => publicJwk) });
    response.writeHead(200, { 'Content-Type': 'application/json' }).end(body);
  };

  /** The key that signs now. */
  keyOf(tenant: TenantConfig): SigningKey {
    return this.keys.get(tenant)!.at(-1)!;
  }

  /** The tenant signs with a new key and still publishes the old ones. */
  async rotate(tenant: TenantConfig): Promise<void> {
    this.keys.get(tenant)!.push(await newKey());
  }

  static claims(tenant: TenantConfig): Record<string, unknown> {
    const now = Math.floor(Date.now() / 1000);
    return {
      iss: tenant.issuer,
      sub: 'some-user',
      aud: ['account', tenant.audience],
      iat: now,
      exp: now + 300,
      jti: crypto.randomUUID(),
      typ: 'Bearer',
    };
  }

  /** A good token of the tenant, but for the changes. A claim that is changed to undefined is left out. */
  token(tenant: TenantConfig, changes: Record<string, unknown> = {}): Promise<string> {
    return FakeIssuer.sign(this.keyOf(tenant), { ...FakeIssuer.claims(tenant), ...changes });
  }

  static sign(
    key: SigningKey,
    claims: Record<string, unknown>,
    header: Partial<JWTHeaderParameters> = {},
  ): Promise<string> {
    return new SignJWT(claims).setProtectedHeader({ alg: 'RS256', kid: key.id, ...header }).sign(key.privateKey);
  }

  async stop(): Promise<void> {
    await new Promise<void>((resolve) => {
      this.server.close(() => resolve());
      this.server.closeAllConnections();
    });
  }
}
