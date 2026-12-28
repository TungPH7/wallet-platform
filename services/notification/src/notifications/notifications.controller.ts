import { All, Controller, Get, Header, Inject, Query } from '@nestjs/common';
import { CurrentCaller, Public } from '../auth/access-token.guard.js';
import type { Caller } from '../auth/access-tokens.js';
import { methodNotAllowed } from '../problem/method-not-allowed.js';
import { ServiceError } from '../problem/service-error.js';
import type { Notification } from './notification.model.js';
import { NotificationRepository } from './notification.repository.js';

/** contracts/openapi/notification-v1.yaml describes these. */
type NotificationView = Omit<Notification, 'tenantId' | 'recipientSubject' | 'createdAt'> & { createdAt: string };

const DEFAULT_LIMIT = 20;
const MAX_LIMIT = 100;

@Controller('v1/notifications')
export class NotificationsController {
  constructor(@Inject(NotificationRepository) private readonly repository: NotificationRepository) {}

  /** The latest notifications of the caller, newest first. Tenant and user come from the token only. */
  @Get()
  @Header('Cache-Control', 'no-store')
  async list(
    @CurrentCaller() { tenantId, subject }: Caller,
    @Query('limit') limit: unknown,
  ): Promise<{ items: NotificationView[] }> {
    const notifications = await this.repository.listForRecipient(tenantId, subject, limitOf(limit));
    return { items: notifications.map(viewOf) };
  }

  /** Comes after the handler of GET: the first that fits answers. */
  @All()
  @Public()
  otherMethod(): never {
    return methodNotAllowed();
  }
}

/** A parameter that is sent twice arrives as a list, and is refused like any other value that is no number. */
function limitOf(value: unknown): number {
  if (value === undefined) return DEFAULT_LIMIT;
  const limit = typeof value === 'string' && /^[1-9]\d{0,2}$/.test(value) ? Number(value) : 0;
  if (limit < 1 || limit > MAX_LIMIT) throw new ServiceError('INVALID_LIMIT');
  return limit;
}

/** Names each field, so that a new field of the model is not published by accident. */
function viewOf({ id, type, amount, currency, fromWalletNumber, createdAt }: Notification): NotificationView {
  return { id, type, amount, currency, fromWalletNumber, createdAt: createdAt.toISOString() };
}
