import { create, type DescFile, fromBinary, type Message } from '@bufbuild/protobuf';
import { RestError } from '@confluentinc/schemaregistry/dist/rest-error.js';
import {
  RuleMode,
  RulePhase,
  type SchemaInfo,
  SchemaRegistryClient,
} from '@confluentinc/schemaregistry/dist/schemaregistry-client.js';
import { PROTOBUF_TYPE, ProtobufDeserializer } from '@confluentinc/schemaregistry/dist/serde/protobuf.js';
import { SchemaId, SerdeType, SubjectNameStrategyType } from '@confluentinc/schemaregistry/dist/serde/serde.js';
import { type TransferCompleted, TransferCompletedSchema } from '@wallet-platform/contracts-events';
import type { NotificationConfig } from '../config/notification-config.js';
import { withDeadline } from '../deadline.js';
import { MalformedMessageError } from './malformed-message.error.js';

/**
 * Error codes with which the registry says that it does not have the schema: subject, version or schema not found
 * (https://docs.confluent.io/platform/current/schema-registry/develop/api.html).
 */
const NOT_IN_REGISTRY = new Set([40401, 40402, 40403]);

const undecodable = (detail: string, cause?: unknown): MalformedMessageError =>
  new MalformedMessageError('undecodable', `cannot decode the message: ${detail}`, { cause });

const textOf = (error: unknown): string => (error instanceof Error ? error.message : String(error));

/** Runs a step that looks at the message only, so that its failure is a fault of the message. */
function readMessage<T>(step: () => T): T {
  try {
    return step();
  } catch (error) {
    throw undecodable(textOf(error), error);
  }
}

/** True for a schema of the other two kinds that the registry knows. Both are JSON; Avro is the kind without a name. */
function isAvroOrJson({ schemaType = 'AVRO', schema }: SchemaInfo): boolean {
  if (schemaType !== 'AVRO' && schemaType !== 'JSON') return false;
  try {
    JSON.parse(schema);
    return true;
  } catch {
    return false;
  }
}

/**
 * The event in a message that was read with the schema of its writer. A field which that schema does not have gets its
 * default, and one that this service does not know is dropped.
 */
export function asTransferCompleted(message: Message): TransferCompleted {
  const { $typeName, ...fields } = message as TransferCompleted;
  if ($typeName !== TransferCompletedSchema.typeName) {
    throw new MalformedMessageError('undecodable', `the message is a ${String($typeName)}`);
  }
  return create(TransferCompletedSchema, fields);
}

/**
 * Reads TransferCompleted from the frame of the schema registry: a zero byte, the schema id, then the message.
 *
 * A message is malformed only when that is certain: its frame is wrong, the registry says that it does not have the
 * schema, or the bytes do not fit a schema that was read. Every other error, known or not, is a failure of the registry
 * and a reason to try again (decision 0025, point 12).
 */
export class TransferEventDecoder {
  private readonly client: SchemaRegistryClient;
  private readonly deserializer: ProtobufDeserializer;

  constructor(private readonly config: NotificationConfig['schemaRegistry']) {
    this.client = new SchemaRegistryClient({
      baseURLs: [config.url],
      createAxiosDefaults: { timeout: config.timeoutMs },
      // The caller decides about another attempt.
      maxRetries: 0,
    });
    // The subject is <topic>-value, as in wallet-ledger. The default would ask the registry for it.
    this.deserializer = new ProtobufDeserializer(this.client, SerdeType.VALUE, {
      subjectNameStrategyType: SubjectNameStrategyType.TOPIC,
    });
  }

  /**
   * Fails with a MalformedMessageError when the message cannot be read, and with another error when the registry gave
   * no usable answer. Schemas that the registry has given are kept, so most messages need no request.
   */
  async decode(topic: string, payload: Buffer | null): Promise<TransferCompleted> {
    if (payload === null || payload.length === 0)
      throw new MalformedMessageError('undecodable', 'the message is empty');
    const id = new SchemaId(PROTOBUF_TYPE);
    const bytes = readMessage(() => {
      const headerLength = id.fromBytes(payload);
      if (headerLength > payload.length) throw new Error('the frame ends too early');
      return payload.subarray(headerLength);
    });
    const file = await withDeadline('schema registry', this.config.timeoutMs, this.schemaOf(topic, id));
    const message = readMessage(() =>
      fromBinary(this.deserializer.toMessageDescFromIndexes(file, id.messageIndexes ?? [0]), bytes),
    );
    return asTransferCompleted(message);
  }

  private async schemaOf(topic: string, id: SchemaId): Promise<DescFile> {
    const info = await this.askForSchema(topic, id);
    try {
      return await this.readSchema(info);
    } catch (error) {
      if (error instanceof MalformedMessageError) throw error;
      // The client keeps every answer that is not empty and does not look at it (getBySubjectAndId and getByGuid in
      // schemaregistry-client.js). This is its way to forget one; the good ones are asked for again.
      this.client.clearCaches();
      throw new Error(`the answer of the schema registry is not a usable schema: ${textOf(error)}`, { cause: error });
    }
  }

  private async askForSchema(topic: string, { id, guid }: SchemaId): Promise<SchemaInfo> {
    try {
      if (guid !== undefined) return await this.client.getByGuid(guid, 'serialized');
      return await this.client.getBySubjectAndId(await this.deserializer.subjectName(topic), Number(id), 'serialized');
    } catch (error) {
      if (error instanceof RestError && NOT_IN_REGISTRY.has(error.errorCode)) throw undecodable(error.message, error);
      throw error;
    }
  }

  /** The answer can be anything, whatever its type says: a wrong address or a proxy answers too. */
  private async readSchema(info: SchemaInfo): Promise<DescFile> {
    // JSON.parse takes null, numbers and booleans, and Buffer.from takes a list of bytes. A registry sends text.
    if (typeof info.schema !== 'string') throw new Error('the schema is not text');
    if (isAvroOrJson(info)) throw undecodable('the schema is not a Protobuf one');
    if (info.schemaType !== PROTOBUF_TYPE) throw new Error(`the kind of schema is ${String(info.schemaType)}`);
    for (const phase of [RulePhase.DOMAIN, RulePhase.ENCODING]) {
      // Such a rule changes what the bytes mean, for example by encryption, and this service has none of them.
      if (info.ruleSet && this.deserializer.hasRules(info.ruleSet, phase, RuleMode.READ))
        throw new Error('it has a rule for readers, which this service cannot run');
    }
    const file = await this.deserializer.toFileDesc(this.client, info);
    if (file.messages.length === 0) throw new Error('it has no message');
    return file;
  }
}
