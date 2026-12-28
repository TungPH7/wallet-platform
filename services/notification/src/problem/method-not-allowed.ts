import { ServiceError } from './service-error.js';

/** For the handler of the other methods of a path that only has GET. NestJS alone would say the path is unknown. */
export function methodNotAllowed(): never {
  throw new ServiceError('METHOD_NOT_ALLOWED', { Allow: 'GET, HEAD' });
}
