import { expect, test } from 'vitest';
import en from './messages/en.json';
import vi from './messages/vi.json';

/** The path of every text, with the text. */
function texts(node: object, prefix = ''): [string, unknown][] {
  return Object.entries(node).flatMap(([key, value]) =>
    typeof value === 'object' && value !== null ? texts(value, `${prefix}${key}.`) : [[prefix + key, value]],
  );
}

test('everyMessageKeyExistsInBothLanguages_IT06', () => {
  const vietnamese = texts(vi);
  const english = texts(en);

  expect(vietnamese.length).toBeGreaterThan(0);
  expect(vietnamese.map(([key]) => key).sort()).toEqual(english.map(([key]) => key).sort());
  for (const [key, value] of [...vietnamese, ...english]) expect(value, key).toMatch(/\S/);
});
