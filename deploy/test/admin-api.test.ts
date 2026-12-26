import { expect, test } from 'vitest';
import { adminPath } from './admin-api';

test('adminPathEncodesEachSegment', () => {
  const plain = ['alpha', 'users', '4b8e6c1a', 'credentials'];
  expect(adminPath(...plain).split('/')).toEqual(plain);
  expect(adminPath('alpha', 'clients', 'a b?c#d')).toBe('alpha/clients/a%20b%3Fc%23d');
});

test('adminPathKeepsASegmentInItsPlace', () => {
  expect(adminPath('alpha', 'users', '../../beta').split('/')).toHaveLength(3);
  // The URL parser resolves these two whatever their encoding, so they are refused.
  for (const segment of ['.', '..', '']) {
    expect(() => adminPath('alpha', 'users', segment, 'credentials')).toThrow('path segment');
  }
});
