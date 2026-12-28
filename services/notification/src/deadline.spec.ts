import { expect, test } from 'vitest';
import { DeadlineExceededError, withDeadline } from './deadline.js';

test('gives the result of an operation that ends in time', async () => {
  await expect(withDeadline('work', 1000, Promise.resolve(7))).resolves.toBe(7);
});

test('passes on the error of the operation', async () => {
  await expect(withDeadline('work', 1000, Promise.reject(new Error('broken')))).rejects.toThrow('broken');
});

test('fails when the operation takes too long, and names it', async () => {
  const failure = withDeadline('work', 10, new Promise(() => undefined));

  await expect(failure).rejects.toThrow(DeadlineExceededError);
  await expect(failure).rejects.toThrow('work: no answer within 10 ms');
});
