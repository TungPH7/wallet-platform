import { BadRequestException, NotFoundException } from '@nestjs/common';
import { MongoNetworkError, MongoNetworkTimeoutError, MongoServerError, MongoServerSelectionError } from 'mongodb';
import { expect, test } from 'vitest';
import { DeadlineExceededError } from '../deadline.js';
import { serviceErrorOf } from './problem.filter.js';
import { ServiceError } from './service-error.js';

test.each([
  [new DeadlineExceededError('slow'), 'DEPENDENCY_TIMEOUT'],
  [new MongoServerSelectionError('nobody', {} as never), 'DEPENDENCY_TIMEOUT'],
  [new MongoNetworkTimeoutError('slow'), 'DEPENDENCY_TIMEOUT'],
  [new MongoNetworkError('closed'), 'UPSTREAM_UNAVAILABLE'],
  [new MongoServerError({ message: 'not authorized' }), 'INTERNAL_ERROR'],
  [new BadRequestException(), 'INTERNAL_ERROR'],
  ['text', 'INTERNAL_ERROR'],
])('keeps the cause of what it translates: %s', (thrown, code) => {
  expect(serviceErrorOf(thrown)).toMatchObject({ code, cause: thrown });
});

test('an unknown path has no cause to log, and a ServiceError stays what it is', () => {
  expect(serviceErrorOf(new NotFoundException()).code).toBe('NOT_FOUND');
  const own = new ServiceError('INVALID_LIMIT');
  expect(serviceErrorOf(own)).toBe(own);
});
