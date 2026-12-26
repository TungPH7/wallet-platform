import { PassThrough } from 'node:stream';
import { expect, test } from 'vitest';
import { recordOutput, startFailure } from '../src/start-failure';

test('startFailureShowsTheLastOutputWithoutSecrets', () => {
  const stream = new PassThrough();
  const output = recordOutput();
  output.consume(stream);
  const early = Array.from({ length: 100 }, (_, index) => `line ${index}`).join('\n');
  stream.emit('data', `${early}\nERROR: import failed for a-secr`);
  stream.emit('data', 'et-value\n');

  const { message } = startFailure('Keycloak', new Error('not ready, a-secret-value'), output.lines(), [
    'a-secret-value',
  ]);
  expect(message).toContain('Keycloak did not start: not ready, ***');
  expect(message).toContain('ERROR: import failed for ***');
  expect(message).not.toContain('a-secret-value');
  expect(message).not.toMatch(/^line 0$/m);
});

test('startFailureDoesNotRepeatOutputThatIsInTheReason', () => {
  const { message } = startFailure('Keycloak', new Error('exited, last logs: ERROR: boom'), ['ERROR: boom'], []);
  expect(message).toBe('Keycloak did not start: exited, last logs: ERROR: boom');
});
