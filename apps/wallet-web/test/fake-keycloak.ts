import { createHash, randomUUID } from 'node:crypto';
import { createServer, type IncomingMessage, type Server, type ServerResponse } from 'node:http';
import type { AddressInfo } from 'node:net';
import { text } from 'node:stream/consumers';
import { type CryptoKey, exportJWK, generateKeyPair, type JWK, SignJWT } from 'jose';
import type { TenantConfig } from '@wallet-platform/platform-support';

const ENDPOINTS = '/protocol/openid-connect';

interface Grant {
  nonce: string;
  challenge: string;
  redirectUri: string;
}

/**
 * The endpoints of Keycloak that the server calls, under the internal address of a tenant. The public address of its
 * issuer never resolves, so a call that mixes the two up fails. The signing key is made when the test runs.
 */
export class FakeKeycloak {
  /** The form of each request to the token endpoint, in order. */
  readonly tokenRequests: URLSearchParams[] = [];
  /** The form of each request to the revocation endpoint, in order. */
  readonly revocations: URLSearchParams[] = [];
  /** Every token that this server has given out. */
  readonly issued: string[] = [];
  /** The revocation endpoint answers 500. */
  failsRevocation = false;
  /** How often the keys were asked for. */
  keyRequests = 0;
  /** The lifetime of the next access tokens. */
  accessTokenSeconds = 300;
  /** How long each endpoint waits before it answers. */
  delayMs = 0;
  /** Signs ID tokens with a key that it does not publish, as somebody else would. */
  signsWithAnotherKey = false;
  /** The token endpoint refuses every refresh token, as after the end of the session in Keycloak. */
  refusesRefresh = false;

  private readonly grants = new Map<string, Grant>();

  private constructor(
    private readonly server: Server,
    readonly origin: string,
    private readonly privateKey: CryptoKey,
    private readonly publicJwk: JWK,
  ) {}

  static async start(): Promise<FakeKeycloak> {
    const { privateKey, publicKey } = await generateKeyPair('RS256');
    const publicJwk = { ...(await exportJWK(publicKey)), kid: randomUUID(), alg: 'RS256', use: 'sig' };
    const server = createServer((request, response) => void keycloak.answer(request, response));
    await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
    const origin = `http://127.0.0.1:${(server.address() as AddressInfo).port}`;
    const keycloak = new FakeKeycloak(server, origin, privateKey, publicJwk);
    return keycloak;
  }

  /** The same tenant with this server as the internal address of its issuer. */
  serve(tenant: TenantConfig): TenantConfig {
    return { ...tenant, issuerInternalUrl: this.origin + new URL(tenant.issuer).pathname };
  }

  /** Plays the login page: takes the address the browser was sent to, gives the one it is sent back to. */
  signIn(authorizationUrl: string): URL {
    const { searchParams, origin, pathname } = new URL(authorizationUrl);
    const parameter = (name: string): string => searchParams.get(name) ?? '';
    const code = randomUUID();
    const redirectUri = parameter('redirect_uri');
    this.grants.set(code, { nonce: parameter('nonce'), challenge: parameter('code_challenge'), redirectUri });
    const back = new URL(redirectUri);
    back.searchParams.set('state', parameter('state'));
    back.searchParams.set('iss', origin + pathname.replace(`${ENDPOINTS}/auth`, ''));
    back.searchParams.set('code', code);
    return back;
  }

  async stop(): Promise<void> {
    this.server.closeAllConnections();
    await new Promise((resolve) => this.server.close(resolve));
  }

  private async answer(request: IncomingMessage, response: ServerResponse): Promise<void> {
    const path = request.url ?? '';
    const send = (status: number, body: unknown): void => {
      response.writeHead(status, { 'Content-Type': 'application/json' }).end(JSON.stringify(body));
    };
    const wait = async (): Promise<void> => {
      if (this.delayMs > 0) await new Promise((resolve) => setTimeout(resolve, this.delayMs));
    };
    if (path.endsWith(`${ENDPOINTS}/certs`)) {
      this.keyRequests += 1;
      await wait();
      return send(200, { keys: [this.publicJwk] });
    }
    if (path.endsWith(`${ENDPOINTS}/revoke`)) {
      this.revocations.push(new URLSearchParams(await text(request)));
      await wait();
      if (this.failsRevocation) return send(500, {});
      response.writeHead(200).end();
      return;
    }
    if (!path.endsWith(`${ENDPOINTS}/token`)) return send(404, {});

    const form = new URLSearchParams(await text(request));
    this.tokenRequests.push(form);
    await wait();

    let nonce: string | undefined;
    if (form.get('grant_type') === 'authorization_code') {
      const grant = this.grants.get(form.get('code') ?? '');
      this.grants.delete(form.get('code') ?? '');
      const challenge = createHash('sha256')
        .update(form.get('code_verifier') ?? '')
        .digest('base64url');
      if (grant?.challenge !== challenge || grant.redirectUri !== form.get('redirect_uri')) {
        return send(400, { error: 'invalid_grant' });
      }
      nonce = grant.nonce;
    } else if (this.refusesRefresh) {
      return send(400, { error: 'invalid_grant' });
    }
    const signingKey = this.signsWithAnotherKey ? (await generateKeyPair('RS256')).privateKey : this.privateKey;
    // The public address, although the request came to the internal one.
    const issuer = `http://keycloak.invalid${path.replace(`${ENDPOINTS}/token`, '')}`;
    const answer = {
      token_type: 'Bearer',
      expires_in: this.accessTokenSeconds,
      refresh_expires_in: 1800,
      access_token: `access-${randomUUID()}`,
      refresh_token: `refresh-${randomUUID()}`,
      id_token: await new SignJWT({ nonce, name: 'Some User' })
        .setProtectedHeader({ alg: 'RS256', kid: this.publicJwk.kid })
        .setIssuer(issuer)
        .setAudience(form.get('client_id') ?? '')
        .setSubject('some-user')
        .setIssuedAt()
        .setExpirationTime('5m')
        .sign(signingKey),
    };
    this.issued.push(answer.access_token, answer.refresh_token, answer.id_token);
    send(200, answer);
  }
}
