import { getContainerRuntimeClient } from 'testcontainers';
import { DOCKER_ANSWER_TIMEOUT_MS } from './settings';

/** Fails with one clear message when Docker is missing, stopped or does not answer. */
export async function requireDocker(
  timeoutMs: number = DOCKER_ANSWER_TIMEOUT_MS,
  connect: () => Promise<unknown> = getContainerRuntimeClient,
): Promise<void> {
  let timer: NodeJS.Timeout | undefined;
  const silence = new Promise<never>((_, reject) => {
    timer = setTimeout(() => reject(new Error(`no answer within ${timeoutMs} ms`)), timeoutMs);
  });
  try {
    await Promise.race([connect(), silence]);
  } catch (cause) {
    const reason = cause instanceof Error ? cause.message : String(cause);
    throw new Error(
      `Docker is not reachable (${reason}). This test runs real containers: start Docker and run it again.`,
      { cause },
    );
  } finally {
    clearTimeout(timer);
  }
}
