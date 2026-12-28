import { readFileSync } from 'node:fs';
import { Ajv, type ValidateFunction } from 'ajv';
import { parse } from 'yaml';

interface Contract {
  paths: Record<string, { get: { responses: Record<string, { content: Record<string, unknown> }> } }>;
}

const contract = parse(
  readFileSync(new URL('../../../contracts/openapi/notification-v1.yaml', import.meta.url), 'utf8'),
) as Contract;

// Not strict: the file is an OpenAPI document, and has words that JSON Schema does not know. Ajv only has the formats
// that it is given (https://ajv.js.org/guide/formats.html); the ones for numbers say no more than type and range do.
const ajv = new Ajv({
  strict: false,
  allErrors: true,
  formats: {
    int32: true,
    int64: true,
    'uri-reference': /^\S*$/,
    'date-time': /^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(\.\d+)?(Z|[+-]\d\d:\d\d)$/,
  },
});
ajv.addSchema(contract, 'contract');

/** What is wrong with an answer to GET of the path: nothing when status, media type and body are in the contract. */
export function violations(path: string, status: number, contentType: string, body: unknown): string[] {
  const declared = contract.paths[path]?.get.responses[status];
  if (!declared) return [`the contract has no status ${status}`];
  const mediaType = contentType.split(';')[0]!;
  if (!(mediaType in declared.content)) return [`the contract has no ${mediaType} for status ${status}`];

  const pointer = ['paths', path, 'get', 'responses', String(status), 'content', mediaType, 'schema']
    .map((part) => encodeURIComponent(part.replaceAll('~', '~0').replaceAll('/', '~1')))
    .join('/');
  const validate = ajv.getSchema(`contract#/${pointer}`) as ValidateFunction;
  return validate(body) ? [] : (validate.errors ?? []).map((error) => `${error.instancePath} ${error.message}`);
}
