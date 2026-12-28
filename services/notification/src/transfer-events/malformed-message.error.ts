/** Why a message was skipped: the value of the label `reason` of the metric. */
export const SKIP_REASONS = ['undecodable', 'invalid_content'] as const;
export type SkipReason = (typeof SKIP_REASONS)[number];

/** The message can never be processed, however often it is tried. */
export class MalformedMessageError extends Error {
  override readonly name = 'MalformedMessageError';

  constructor(
    readonly reason: SkipReason,
    message: string,
    options?: ErrorOptions,
  ) {
    super(message, options);
  }
}
