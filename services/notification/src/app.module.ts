import {
  type DynamicModule,
  Inject,
  Module,
  type OnApplicationBootstrap,
  type OnApplicationShutdown,
} from '@nestjs/common';
import type { NotificationConfig } from './config/notification-config.js';
import { HealthController } from './health/health.controller.js';
import { NotificationRepository } from './notifications/notification.repository.js';
import { SkippedEventsCounter } from './transfer-events/skipped-events.counter.js';
import { TransferEventDecoder } from './transfer-events/transfer-event.decoder.js';
import { TransferEventsConsumer } from './transfer-events/transfer-events.consumer.js';

/** The parts of the service. The consumer starts with the application and stops before MongoDB is closed. */
@Module({ controllers: [HealthController] })
export class AppModule implements OnApplicationBootstrap, OnApplicationShutdown {
  constructor(
    @Inject(TransferEventsConsumer) private readonly consumer: TransferEventsConsumer,
    @Inject(NotificationRepository) private readonly repository: NotificationRepository,
  ) {}

  static with(config: NotificationConfig, onGiveUp: () => void): DynamicModule {
    return {
      module: AppModule,
      providers: [
        { provide: NotificationRepository, useFactory: () => new NotificationRepository(config.mongo) },
        {
          provide: TransferEventsConsumer,
          useFactory: (repository: NotificationRepository) =>
            new TransferEventsConsumer(
              config.consumer,
              new TransferEventDecoder(config.schemaRegistry),
              repository,
              new SkippedEventsCounter(config.consumer.topic),
              config.shutdownTimeoutMs,
              onGiveUp,
            ),
          inject: [NotificationRepository],
        },
      ],
    };
  }

  /** Does not wait for Kafka or MongoDB: the health endpoints answer from the start. */
  onApplicationBootstrap(): void {
    this.consumer.start();
  }

  async onApplicationShutdown(): Promise<void> {
    await this.consumer.stop();
    await this.repository.close();
  }
}
