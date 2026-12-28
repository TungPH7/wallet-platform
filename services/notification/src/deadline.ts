/** A dependency did not answer in time. Whether it did the work is unknown. */
export class DeadlineExceededError extends Error {
  override readonly name = 'DeadlineExceededError';
}

/**
 * The result of `operation`, or a DeadlineExceededError after `limitMs`. The operation itself is not stopped: its late
 * result is dropped.
 */
export async function withDeadline<T>(what: string, limitMs: number, operation: Promise<T>): Promise<T> {
  let timer: NodeJS.Timeout | undefined;
  const deadline = new Promise<never>((_, reject) => {
    timer = setTimeout(() => reject(new DeadlineExceededError(`${what}: no answer within ${limitMs} ms`)), limitMs);
  });
  try {
    return await Promise.race([operation, deadline]);
  } finally {
    clearTimeout(timer);
  }
}
