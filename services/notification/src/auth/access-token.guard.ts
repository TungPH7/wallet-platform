import type { IncomingMessage } from 'node:http';
import { type CanActivate, createParamDecorator, type ExecutionContext, Logger, SetMetadata } from '@nestjs/common';
import type { Reflector } from '@nestjs/core';
import { ServiceError } from '../problem/service-error.js';
import { type AccessTokens, type Caller, InvalidTokenError, KeysNotLoadedError } from './access-tokens.js';

const PUBLIC = Symbol('public');
const CALLER = Symbol('caller');

type AuthenticatedRequest = IncomingMessage & { [CALLER]?: Caller };

/** Opens a handler, or every handler of a controller, to requests without a token. */
export const Public = () => SetMetadata(PUBLIC, true);

/** The parameter of a handler that gets the caller. A handler that is public has none. */
export const CurrentCaller = createParamDecorator((_: unknown, context: ExecutionContext): Caller => {
  const caller = context.switchToHttp().getRequest<AuthenticatedRequest>()[CALLER];
  if (!caller) throw new Error('a public handler has no caller');
  return caller;
});

// RFC 6750, section 2.1.
const BEARER = /^Bearer ([\w\-.~+/]+=*)$/i;

/** Lets a request through only with a good access token, unless its handler is public. */
export class AccessTokenGuard implements CanActivate {
  private readonly logger = new Logger(AccessTokenGuard.name);

  constructor(
    private readonly reflector: Reflector,
    private readonly tokens: AccessTokens,
  ) {}

  async canActivate(context: ExecutionContext): Promise<boolean> {
    if (this.reflector.getAllAndOverride<boolean>(PUBLIC, [context.getHandler(), context.getClass()])) return true;

    const request = context.switchToHttp().getRequest<AuthenticatedRequest>();
    // Node keeps the first of several such headers in `headers`, which would hide the others.
    const [header, ...others] = request.headersDistinct['authorization'] ?? [];
    // RFC 6750, section 3: an error code only when a token was sent.
    if (header === undefined || !/^Bearer/i.test(header)) throw refusal('Bearer');
    const token = BEARER.exec(header)?.[1];
    if (token === undefined || others.length > 0) throw refusal('Bearer error="invalid_token"');

    try {
      request[CALLER] = await this.tokens.callerOf(token);
      return true;
    } catch (error) {
      if (error instanceof InvalidTokenError) {
        // What is wrong with the token stays in the service.
        this.logger.debug(`refused a token: ${error.message}`);
        throw refusal('Bearer error="invalid_token"');
      }
      if (error instanceof KeysNotLoadedError) {
        throw new ServiceError(error.timedOut ? 'DEPENDENCY_TIMEOUT' : 'UPSTREAM_UNAVAILABLE', {}, { cause: error });
      }
      throw error;
    }
  }
}

const refusal = (challenge: string): ServiceError =>
  new ServiceError('UNAUTHENTICATED', { 'WWW-Authenticate': challenge });
