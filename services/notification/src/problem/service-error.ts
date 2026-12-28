/** Every error code that this service answers with. Status and text of each are in the error catalog. */
export const NOTIFICATION_ERROR_CODES = [
  'UNAUTHENTICATED',
  'INVALID_LIMIT',
  'NOT_FOUND',
  'METHOD_NOT_ALLOWED',
  'UPSTREAM_UNAVAILABLE',
  'DEPENDENCY_TIMEOUT',
  'INTERNAL_ERROR',
] as const;

export type NotificationErrorCode = (typeof NOTIFICATION_ERROR_CODES)[number];

/** Ends a request with an error answer. The cause is for the log; the caller sees only the code and its text. */
export class ServiceError extends Error {
  override readonly name = 'ServiceError';

  constructor(
    readonly code: NotificationErrorCode,
    readonly headers: Readonly<Record<string, string>> = {},
    options?: ErrorOptions,
  ) {
    super(code, options);
  }
}
