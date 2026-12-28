import type { IncomingMessage, ServerResponse } from 'node:http';
import { type ArgumentsHost, Catch, type ExceptionFilter, Logger, NotFoundException } from '@nestjs/common';
import { messageFor, preferredLocale, statusOf } from '@wallet-platform/platform-support';
import { MongoNetworkError, MongoNetworkTimeoutError, MongoServerSelectionError } from 'mongodb';
import { DeadlineExceededError } from '../deadline.js';
import { ServiceError } from './service-error.js';

const TIMEOUTS = [DeadlineExceededError, MongoServerSelectionError, MongoNetworkTimeoutError];

/** The answer for anything that was thrown. Only a ServiceError chooses its own. */
export function serviceErrorOf(error: unknown): ServiceError {
  if (error instanceof ServiceError) return error;
  if (error instanceof NotFoundException) return new ServiceError('NOT_FOUND'); // NestJS: no route has this path
  if (TIMEOUTS.some((type) => error instanceof type)) {
    return new ServiceError('DEPENDENCY_TIMEOUT', {}, { cause: error });
  }
  if (error instanceof MongoNetworkError) return new ServiceError('UPSTREAM_UNAVAILABLE', {}, { cause: error });
  return new ServiceError('INTERNAL_ERROR', {}, { cause: error });
}

/**
 * Gives every error the common form (RFC 9457 with a `code`), in the language of the request. The catalog has one
 * sentence for each code, so title and detail are the same.
 */
@Catch()
export class ProblemFilter implements ExceptionFilter {
  private readonly logger = new Logger(ProblemFilter.name);

  catch(thrown: unknown, host: ArgumentsHost): void {
    const request = host.switchToHttp().getRequest<IncomingMessage>();
    const response = host.switchToHttp().getResponse<ServerResponse>();
    const error = serviceErrorOf(thrown);
    const status = statusOf(error.code);
    this.log(error, status);
    if (response.headersSent) {
      response.destroy(); // half an answer must not look like a whole one
      return;
    }

    const message = messageFor(error.code, preferredLocale(request.headers['accept-language']));
    const body = { type: 'about:blank', title: message, status, detail: message, code: error.code };
    response.statusCode = status;
    for (const [name, value] of Object.entries(error.headers)) response.setHeader(name, value);
    response.setHeader('Content-Type', 'application/problem+json');
    response.setHeader('Cache-Control', 'no-store');
    response.end(JSON.stringify(body));
  }

  private log(error: ServiceError, status: number): void {
    const { cause } = error;
    if (error.code === 'INTERNAL_ERROR') {
      this.logger.error(cause instanceof Error ? (cause.stack ?? cause.message) : String(cause));
    } else if (status >= 500) {
      this.logger.warn(`${error.code}: ${cause instanceof Error ? cause.message : String(cause)}`);
    }
  }
}
