import type { Readable } from 'node:stream';

const LAST_LINES = 40;

/** Collects what a container prints, so that a failed start can show it: the container is gone by then. */
export function recordOutput(): { consume: (stream: Readable) => void; lines: () => string[] } {
  let text = '';
  return {
    consume: (stream) => {
      stream.on('data', (chunk: Buffer | string) => {
        text += chunk.toString();
      });
    },
    lines: () => text.split(/\r?\n/).filter((line) => line !== ''),
  };
}

/** The error of a container that did not start: the reason and its last output, with every secret masked. */
export function startFailure(name: string, cause: unknown, lines: string[], secrets: string[]): Error {
  const reason = cause instanceof Error ? cause.message : String(cause);
  // Testcontainers puts the output into its message when the container exited, and leaves it out on a timeout.
  const output = lines.slice(-LAST_LINES).filter((line) => !reason.includes(line));
  const text = [`${name} did not start: ${reason}`, ...(output.length > 0 ? ['Its last output:', ...output] : [])].join(
    '\n',
  );
  // Without `cause`: a test runner prints it too, and it is not masked.
  return new Error(secrets.reduce((masked, secret) => masked.replaceAll(secret, '***'), text));
}
