import {
  type DynamicModule,
  Inject,
  Module,
  type OnApplicationBootstrap,
  type OnApplicationShutdown,
} from '@nestjs/common';
import { APP_FILTER, APP_GUARD, Reflector } from '@nestjs/core';
import { loadTenants } from '@wallet-platform/platform-support';
import { AccessTokenGuard } from './auth/access-token.guard.js';
import { AccessTokens } from './auth/access-tokens.js';
import type { NotificationConfig } from './config/notification-config.js';
import { HealthController } from './health/health.controller.js';
import { NotificationRepository } from './notifications/notification.repository.js';
import { NotificationsController } from './notifications/notifications.controller.js';
import { ProblemFilter } from './problem/problem.filter.js';
import { SkippedEventsCounter } from './transfer-events/skipped-events.counter.js';
import { TransferEventDecoder } from './transfer-events/transfer-event.decoder.js';
import { TransferEventsConsumer } from './transfer-events/transfer-events.consumer.js';

/** The parts of the service. The consumer starts with the application and stops before MongoDB is closed. */
@Module({ controllers: [HealthController, NotificationsController] })
export class AppModule implements OnApplicationBootstrap, OnApplicationShutdown {
  constructor(
    @Inject(TransferEventsConsumer) private readonly consumer: TransferEventsConsumer,
    @Inject(NotificationRepository) private readonly repository: NotificationRepository,
  ) {}

  /** Reads the tenants file, and fails when that is missing or wrong. */
  static with(config: NotificationConfig, onGiveUp: () => void): DynamicModule {
    const tokens = new AccessTokens(loadTenants(config.identity.tenantsFile), config.identity.fetchTimeoutMs);
    return {
      module: AppModule,
      providers: [
        // For every handler: one that needs no token has to say so.
        {
          provide: APP_GUARD,
          useFactory: (reflector: Reflector) => new AccessTokenGuard(reflector, tokens),
          inject: [Reflector],
        },
        { provide: APP_FILTER, useClass: ProblemFilter },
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
