import { expect, test } from 'vitest';
import { requireDocker } from '../src/docker';

test('missingDockerFailsWithAClearMessage', async () => {
  const unreachable = () => Promise.reject(new Error('Could not find a working container runtime strategy'));
  await expect(requireDocker(50, unreachable)).rejects.toThrow(/Docker is not reachable.*start Docker/);
});

test('silentDockerFailsInsteadOfHanging', async () => {
  const silent = () => new Promise<never>(() => {});
  await expect(requireDocker(50, silent)).rejects.toThrow(/Docker is not reachable.*no answer within 50 ms/);
});
