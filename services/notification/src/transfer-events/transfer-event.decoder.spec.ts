import { createServer, type Server } from 'node:http';
import type { AddressInfo } from 'node:net';
import { create, type Message, toBinary } from '@bufbuild/protobuf';
import { FileDescriptorProtoSchema, TimestampSchema } from '@bufbuild/protobuf/wkt';
import { type TransferCompleted, TransferCompletedSchema } from '@wallet-platform/contracts-events';
import { afterEach, beforeEach, expect, test } from 'vitest';
import { MalformedMessageError } from './malformed-message.error.js';
import { asTransferCompleted, TransferEventDecoder } from './transfer-event.decoder.js';

interface Answer {
  status?: number;
  body?: string;
  location?: string;
}

const eventSchema = Buffer.from(toBinary(FileDescriptorProtoSchema, TransferCompletedSchema.file.proto));
const otherSchema = toBinary(FileDescriptorProtoSchema, TimestampSchema.file.proto);
const schemaAnswer = (fields: object = {}): Answer => ({
  body: JSON.stringify({ schemaType: 'PROTOBUF', schema: eventSchema.toString('base64'), ...fields }),
});
const registryError = (status: number, code: number): Answer => ({
  status,
  body: JSON.stringify({ error_code: code, message: 'from the registry' }),
});

/** The frame of the registry: a zero byte, the schema id, and a zero for "the first message of the schema". */
const HEADER = Buffer.from([0, 0, 0, 0, 1, 0]);
const event = create(TransferCompletedSchema, { eventId: 'event-1', amount: 5n });
const frame = Buffer.concat([HEADER, toBinary(TransferCompletedSchema, event)]);

let registry: Server;
let answer: Answer;
let requests: number;
let decoder: TransferEventDecoder;

beforeEach(async () => {
  requests = 0;
  registry = createServer((request, response) => {
    requests++;
    if (request.url === '/login') return response.end('<html>login</html>');
    const { status = 200, body = '', location } = answer;
    return response.writeHead(status, location === undefined ? {} : { location }).end(body);
  });
  await new Promise<void>((resolve) => registry.listen(0, '127.0.0.1', resolve));
  const { port } = registry.address() as AddressInfo;
  decoder = new TransferEventDecoder({ url: `http://127.0.0.1:${port}`, timeoutMs: 1000 });
});
afterEach(() => {
  registry.closeAllConnections();
  registry.close();
});

/** What `decode` fails with. */
const failure = (payload: Buffer | null = frame): Promise<unknown> =>
  decoder.decode('topic', payload).then(
    () => undefined,
    (error: unknown) => error,
  );

test('reads an event, and asks the registry once for a schema', async () => {
  answer = schemaAnswer();

  expect(await decoder.decode('topic', frame)).toEqual(event);
  expect(await decoder.decode('topic', frame)).toEqual(event);
  expect(requests).toBe(1);
});

test('reads an event whose schema has a rule for writers only', async () => {
  answer = schemaAnswer({ ruleSet: { domainRules: [{ name: 'check', mode: 'WRITE' }] } });

  expect(await decoder.decode('topic', frame)).toEqual(event);
});

// None of these says anything about the message, so it must come again.
test.each<[string, Answer]>([
  ['200 with a web page', { body: '<html>maintenance</html>' }],
  ['200 with nothing', {}],
  ['200 with an empty object', { body: '{}' }],
  ['200 with a list', { body: '[]' }],
  ['200 with null', { body: 'null' }],
  ['200 with cut JSON', { body: '{"schemaType":"PROTOBUF","schema":"CgR' }],
  ['200 with an empty schema', schemaAnswer({ schema: '' })],
  ['200 with a schema that is not one', schemaAnswer({ schema: 'aGVsbG8=' })],
  ['200 with a cut schema', schemaAnswer({ schema: eventSchema.subarray(0, 60).toString('base64') })],
  ['200 with a schema that is no text', schemaAnswer({ schema: 5 })],
  ['200 with another schema as a list of bytes', schemaAnswer({ schema: [...otherSchema] })],
  ['200 with null as the schema, without a kind', { body: '{"schema":null}' }],
  ['200 with a number as the schema, without a kind', { body: '{"schema":5}' }],
  ['200 with true as the schema, without a kind', { body: '{"schema":true}' }],
  ['200 with null as a JSON schema', { body: '{"schemaType":"JSON","schema":null}' }],
  ['200 with a number as a JSON schema', { body: '{"schemaType":"JSON","schema":5}' }],
  ['200 with true as a JSON schema', { body: '{"schemaType":"JSON","schema":true}' }],
  ['200 with a schema of a kind that does not exist', schemaAnswer({ schemaType: 'OTHER' })],
  ['200 with text that is no schema of any kind', { body: '{"schema":"hello"}' }],
  ['200 with a rule for readers', schemaAnswer({ ruleSet: { domainRules: [{ name: 'decrypt', mode: 'WRITEREAD' }] } })],
  ['a redirect to a login page', { status: 302, location: '/login' }],
  ['404 from something else', { status: 404, body: '<html>no route</html>' }],
  ['404 with a code that is not about schemas', registryError(404, 404)],
  ['a refused login', registryError(401, 40101)],
  ['an error of the registry', registryError(500, 50001)],
  ['503 with a web page', { status: 503, body: 'busy' }],
])('%s is a failure of the registry, and is forgotten', async (_, bad) => {
  answer = bad;

  expect(await failure()).toBeInstanceOf(Error);
  expect(await failure()).not.toBeInstanceOf(MalformedMessageError);

  answer = schemaAnswer();
  expect(await decoder.decode('topic', frame)).toEqual(event);
});

test('no connection is a failure of the registry', async () => {
  registry.closeAllConnections();
  await new Promise((resolve) => registry.close(resolve));

  const error = await failure();

  expect(error).toBeInstanceOf(Error);
  expect(error).not.toBeInstanceOf(MalformedMessageError);
});

test.each<[string, Buffer | null]>([
  ['no value', null],
  ['an empty value', Buffer.alloc(0)],
  ['no frame', Buffer.from('not a message')],
  ['a frame that ends in the schema id', Buffer.from([0, 0, 0])],
  ['a frame without message indexes', HEADER.subarray(0, 5)],
])('%s is malformed, whatever the registry says', async (_, payload) => {
  answer = { status: 503 };

  expect(await failure(payload)).toBeInstanceOf(MalformedMessageError);
  expect(requests).toBe(0);
});

test.each([40401, 40402, 40403])('code %i of the registry makes the message malformed', async (code) => {
  answer = registryError(404, code);

  expect(await failure()).toBeInstanceOf(MalformedMessageError);
});

test.each<[string, Answer, Buffer]>([
  ['bytes that do not fit the schema', schemaAnswer(), Buffer.concat([HEADER, Buffer.from([10, 50, 1])])],
  ['a message that the schema does not have', schemaAnswer(), Buffer.from([0, 0, 0, 0, 1, 2, 18])],
  ['the schema of an Avro message', { body: '{"schema":"\\"string\\""}' }, frame],
  ['the schema of a JSON message', { body: '{"schemaType":"JSON","schema":"{}"}' }, frame],
])('%s is malformed', async (_, valid, payload) => {
  answer = valid;

  expect(await failure(payload)).toBeInstanceOf(MalformedMessageError);
});

test('refuses a message of another type', () => {
  expect(() => asTransferCompleted(create(TimestampSchema))).toThrow('the message is a google.protobuf.Timestamp');
});

test('a field that the schema of the writer does not have gets its default', () => {
  const written = { $typeName: 'walletplatform.wallet.v1.TransferCompleted', eventId: 'event-1', added: 'later' };

  const read: TransferCompleted = asTransferCompleted(written as Message);

  expect(read).toMatchObject({ eventId: 'event-1', currency: '', amount: 0n });
  expect(read).not.toHaveProperty('added');
});
