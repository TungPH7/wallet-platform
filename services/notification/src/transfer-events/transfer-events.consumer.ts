import { setTimeout as sleep } from 'node:timers/promises';
import { KafkaJS } from '@confluentinc/kafka-javascript';
import { Logger } from '@nestjs/common';
import type { TransferCompleted } from '@wallet-platform/contracts-events';
import type { NotificationConfig } from '../config/notification-config.js';
import type { NotificationRepository } from '../notifications/notification.repository.js';
import { withDeadline } from '../deadline.js';
import { MalformedMessageError } from './malformed-message.error.js';
import type { SkippedEventsCounter } from './skipped-events.counter.js';
import type { TransferEventDecoder } from './transfer-event.decoder.js';
import { notificationOf } from './transfer-notification.js';

/** A message of the topic, as much of it as is needed here. */
export interface IncomingMessage {
  topic: string;
  partition: number;
  message: { offset: string; value: Buffer | null };
}

const textOf = (error: unknown): string => (error instanceof Error ? error.message : String(error));

/**
 * Stores a notification for the recipient of every completed transfer.
 *
 * An offset is committed after its message is stored or, when the message is malformed, skipped. When a dependency
 * fails, the message is tried again; after the last attempt the consumer gives up without a commit and calls
 * `onGiveUp`, which has to end the process: the message comes again after the restart (decision 0025, point 12).
 */
export class TransferEventsConsumer {
  private readonly logger = new Logger(TransferEventsConsumer.name);
  private readonly stopping = new AbortController();
  private consumer: KafkaJS.Consumer | undefined;
  private running: Promise<void> | undefined;
  private joined = false;

  constructor(
    private readonly config: NotificationConfig['consumer'],
    private readonly decoder: Pick<TransferEventDecoder, 'decode'>,
    private readonly repository: Pick<NotificationRepository, 'insertIfAbsent'>,
    private readonly skipped: Pick<SkippedEventsCounter, 'increment'>,
    private readonly shutdownTimeoutMs: number,
    private readonly onGiveUp: () => void,
  ) {}

  /** True while this process is a member of the consumer group. */
  get isInGroup(): boolean {
    return this.joined;
  }

  /** Joins the consumer group in the background, and keeps trying while Kafka is not there. */
  start(): void {
    this.running ??= this.connectUntilStopped();
  }

  /** Leaves the consumer group. A message that is being processed is not committed; it comes again. */
  async stop(): Promise<void> {
    this.stopping.abort();
    // Also ends an attempt to connect, which `running` waits for. The client can take long for that.
    const stopped = Promise.all([this.consumer?.disconnect(), this.running]);
    await withDeadline('leaving the consumer group', this.shutdownTimeoutMs, stopped).catch((error: unknown) =>
      this.logger.warn(textOf(error)),
    );
    this.joined = false;
  }

  /** Stores the notification of an event. Fails with a MalformedMessageError when the content is not valid. */
  async handleEvent(event: TransferCompleted): Promise<void> {
    const notification = notificationOf(event);
    const stored = await this.repository.insertIfAbsent(notification);
    if (!stored) this.logger.log(`event ${notification.id} was stored before; nothing changed`);
  }

  /** Processes one message to its commit, or fails when every attempt has failed or the consumer stops. */
  async handleMessage(incoming: IncomingMessage, commit: () => Promise<void>): Promise<void> {
    const { topic, partition, message } = incoming;
    const position = `topic ${topic}, partition ${partition}, offset ${message.offset}`;
    const { maxAttempts, retryBackoffMs } = this.config;
    for (let attempt = 1; ; attempt++) {
      this.stopping.signal.throwIfAborted();
      try {
        const malformed = await this.storeUnlessMalformed(incoming);
        await commit();
        // Not before the commit: when that fails, the message is read again and would count twice.
        if (malformed) {
          this.logger.error(`skipped a malformed message (${position}): ${malformed.message}`);
          this.skipped.increment(malformed.reason);
        }
        return;
      } catch (error) {
        this.logger.warn(`attempt ${attempt} of ${maxAttempts} failed (${position}): ${textOf(error)}`);
        if (attempt >= maxAttempts) {
          this.logger.error(`giving up without committing the offset (${position})`);
          this.stopping.abort();
          this.onGiveUp();
          throw error;
        }
      }
      await sleep(retryBackoffMs, undefined, { signal: this.stopping.signal });
    }
  }

  /** Gives the reason when the message is malformed and nothing was stored. */
  private async storeUnlessMalformed({ topic, message }: IncomingMessage): Promise<MalformedMessageError | undefined> {
    try {
      await this.handleEvent(await this.decoder.decode(topic, message.value));
      return undefined;
    } catch (error) {
      if (error instanceof MalformedMessageError) return error;
      throw error;
    }
  }

  private async connectUntilStopped(): Promise<void> {
    while (!this.stopping.signal.aborted) {
      const consumer = this.newConsumer();
      this.consumer = consumer;
      try {
        await consumer.connect();
        await consumer.subscribe({ topics: [this.config.topic] });
        await consumer.run({
          eachMessage: (incoming) => {
            const { topic, partition, message } = incoming;
            // The committed offset is the next one to read.
            const offset = (BigInt(message.offset) + 1n).toString();
            return this.handleMessage(incoming, () => consumer.commitOffsets([{ topic, partition, offset }]));
          },
        });
        return;
      } catch (error) {
        this.logger.warn(`cannot start to consume from Kafka, trying again: ${textOf(error)}`);
        await consumer.disconnect().catch(() => undefined);
        await sleep(this.config.retryBackoffMs, undefined, { signal: this.stopping.signal }).catch(() => undefined);
      }
    }
  }

  private newConsumer(): KafkaJS.Consumer {
    const { bootstrapServers, groupId } = this.config;
    return new KafkaJS.Kafka({ kafkaJS: { brokers: bootstrapServers, logLevel: KafkaJS.logLevel.WARN } }).consumer({
      kafkaJS: {
        groupId,
        // auto.offset.reset=earliest: where a group without a committed offset starts.
        fromBeginning: true,
        autoCommit: false,
        allowAutoTopicCreation: false,
      },
      rebalance_cb: (event: { code: number }) => {
        this.joined = event.code === KafkaJS.ErrorCodes.ERR__ASSIGN_PARTITIONS;
      },
    });
  }
}
