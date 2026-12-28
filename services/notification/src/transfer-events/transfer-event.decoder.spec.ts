import { create, type Message } from '@bufbuild/protobuf';
import { TimestampSchema } from '@bufbuild/protobuf/wkt';
import { RestError } from '@confluentinc/schemaregistry/dist/rest-error.js';
import { expect, test } from 'vitest';
import { DeadlineExceededError } from '../deadline.js';
import { asTransferCompleted, isRegistryFailure } from './transfer-event.decoder.js';

test.each([
  ['a timeout', new DeadlineExceededError('late')],
  ['no connection', Object.assign(new Error('connect ECONNREFUSED'), { isAxiosError: true })],
  ['an error of the registry', new RestError('backend data store', 500, 50001)],
  ['a refused login', new RestError('unauthorized', 401, 401)],
  ['a 404 that is not from a registry', new RestError('not found', 404, 404)],
])('%s is a failure of the registry', (_, error) => {
  expect(isRegistryFailure(error)).toBe(true);
});

test.each([
  ['a schema the registry does not have', new RestError('schema not found', 404, 40403)],
  ['bytes that do not fit the schema', new RangeError('premature EOF')],
])('%s is not a failure of the registry', (_, error) => {
  expect(isRegistryFailure(error)).toBe(false);
});

test('refuses a message of another type', () => {
  expect(() => asTransferCompleted(create(TimestampSchema))).toThrow('the message is a google.protobuf.Timestamp');
});

test('a field that the schema of the writer does not have gets its default', () => {
  const written = { $typeName: 'walletplatform.wallet.v1.TransferCompleted', eventId: 'event-1', added: 'later' };

  const event = asTransferCompleted(written as Message);

  expect(event).toMatchObject({ eventId: 'event-1', currency: '', amount: 0n });
  expect(event).not.toHaveProperty('added');
});
