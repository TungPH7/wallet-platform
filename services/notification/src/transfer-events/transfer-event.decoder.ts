import { create, type Message } from '@bufbuild/protobuf';
import { RestError } from '@confluentinc/schemaregistry/dist/rest-error.js';
import { SchemaRegistryClient } from '@confluentinc/schemaregistry/dist/schemaregistry-client.js';
import { ProtobufDeserializer } from '@confluentinc/schemaregistry/dist/serde/protobuf.js';
import { SerdeType, SubjectNameStrategyType } from '@confluentinc/schemaregistry/dist/serde/serde.js';
import { type TransferCompleted, TransferCompletedSchema } from '@wallet-platform/contracts-events';
import type { NotificationConfig } from '../config/notification-config.js';
import { DeadlineExceededError, withDeadline } from '../deadline.js';
import { MalformedMessageError } from './malformed-message.error.js';

/**
 * Error codes with which the registry says that it does not have the schema: subject, version or schema not found
 * (https://docs.confluent.io/platform/current/schema-registry/develop/api.html).
 */
const NOT_IN_REGISTRY = new Set([40401, 40402, 40403]);

/**
 * True when the registry gave no usable answer, so that a later attempt can succeed: no connection, a timeout, or any
 * error status other than "I do not have this schema". The client reports the first two as errors of axios.
 */
export function isRegistryFailure(error: unknown): boolean {
  if (error instanceof DeadlineExceededError) return true;
  if (error instanceof RestError) return !NOT_IN_REGISTRY.has(error.errorCode);
  return error instanceof Error && 'isAxiosError' in error && error.isAxiosError === true;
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

/** Reads TransferCompleted from the frame of the schema registry: a zero byte, the schema id, then the message. */
export class TransferEventDecoder {
  private readonly deserializer: ProtobufDeserializer;

  constructor(private readonly config: NotificationConfig['schemaRegistry']) {
    const client = new SchemaRegistryClient({
      baseURLs: [config.url],
      createAxiosDefaults: { timeout: config.timeoutMs },
      // The caller decides about another attempt.
      maxRetries: 0,
    });
    // The subject is <topic>-value, as in wallet-ledger. The default would ask the registry for it.
    this.deserializer = new ProtobufDeserializer(client, SerdeType.VALUE, {
      subjectNameStrategyType: SubjectNameStrategyType.TOPIC,
    });
  }

  /**
   * Fails with a MalformedMessageError when the message cannot be read, and with another error when the registry did
   * not answer. Schemas that the registry has given are kept, so most messages need no request.
   */
  async decode(topic: string, payload: Buffer | null): Promise<TransferCompleted> {
    if (payload === null || payload.length === 0)
      throw new MalformedMessageError('undecodable', 'the message is empty');
    let message: Message;
    try {
      message = await withDeadline(
        'schema registry',
        this.config.timeoutMs,
        this.deserializer.deserialize(topic, payload),
      );
    } catch (error) {
      if (isRegistryFailure(error)) throw error;
      const detail = error instanceof Error ? error.message : String(error);
      throw new MalformedMessageError('undecodable', `cannot decode the message: ${detail}`, { cause: error });
    }
    return asTransferCompleted(message);
  }
}
