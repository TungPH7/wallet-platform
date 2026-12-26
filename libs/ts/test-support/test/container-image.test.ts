import { readFileSync } from 'node:fs';
import { expect, test } from 'vitest';
import { containerImage } from '../src/index';

test('containerImageReadsVersionsFile', () => {
  const versions = readFileSync(new URL('../../../../deploy/versions.env', import.meta.url), 'utf8');
  const image = containerImage('KEYCLOAK_IMAGE');
  expect(versions.split('\n')).toContain(`KEYCLOAK_IMAGE=${image}`);
  expect(image).toMatch(/^.+:.+@sha256:[0-9a-f]{64}$/);
  expect(() => containerImage('NO_SUCH_IMAGE')).toThrow('NO_SUCH_IMAGE');
});
