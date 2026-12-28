import { Controller, Get, HttpCode, Inject, ServiceUnavailableException } from '@nestjs/common';
import { NotificationRepository } from '../notifications/notification.repository.js';
import { TransferEventsConsumer } from '../transfer-events/transfer-events.consumer.js';

/** For the container platform; needs no token. */
@Controller('health')
export class HealthController {
  constructor(
    @Inject(NotificationRepository) private readonly repository: NotificationRepository,
    @Inject(TransferEventsConsumer) private readonly consumer: TransferEventsConsumer,
  ) {}

  /** The process runs. Says nothing about its dependencies: a restart would not bring them back. */
  @Get('live')
  @HttpCode(200)
  live(): { status: string } {
    return { status: 'ok' };
  }

  /** MongoDB answers and the consumer is in its group; 503 otherwise. */
  @Get('ready')
  @HttpCode(200)
  async ready(): Promise<{ status: string }> {
    const mongodb = await this.repository.ping().then(
      () => true,
      () => false,
    );
    const consumer = this.consumer.isInGroup;
    if (!mongodb || !consumer) throw new ServiceUnavailableException({ status: 'unavailable', mongodb, consumer });
    return { status: 'ok' };
  }
}
