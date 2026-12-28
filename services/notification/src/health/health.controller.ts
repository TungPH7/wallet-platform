import type { ServerResponse } from 'node:http';
import { All, Controller, Get, Inject, Res } from '@nestjs/common';
import { Public } from '../auth/access-token.guard.js';
import { NotificationRepository } from '../notifications/notification.repository.js';
import { methodNotAllowed } from '../problem/method-not-allowed.js';
import { TransferEventsConsumer } from '../transfer-events/transfer-events.consumer.js';

/** For the container platform; needs no token. */
@Controller('health')
@Public()
export class HealthController {
  constructor(
    @Inject(NotificationRepository) private readonly repository: NotificationRepository,
    @Inject(TransferEventsConsumer) private readonly consumer: TransferEventsConsumer,
  ) {}

  /** The process runs. Says nothing about its dependencies: a restart would not bring them back. */
  @Get('live')
  live(): { status: string } {
    return { status: 'ok' };
  }

  /** MongoDB answers and the consumer is in its group; 503 otherwise. */
  @Get('ready')
  async ready(@Res({ passthrough: true }) response: ServerResponse): Promise<Record<string, unknown>> {
    const mongodb = await this.repository.ping().then(
      () => true,
      () => false,
    );
    const consumer = this.consumer.isInGroup;
    if (mongodb && consumer) return { status: 'ok' };
    // Not an error answer of the API: it says which part is missing.
    response.statusCode = 503;
    return { status: 'unavailable', mongodb, consumer };
  }

  /** Comes after the handlers of GET: the first that fits answers. */
  @All(['live', 'ready'])
  otherMethod(): never {
    return methodNotAllowed();
  }
}
