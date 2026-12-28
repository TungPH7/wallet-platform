import type { Server } from 'node:http';
import type { INestApplication, LoggerService } from '@nestjs/common';
import { NestFactory } from '@nestjs/core';
import type { NestExpressApplication } from '@nestjs/platform-express';
import { AppModule } from './app.module.js';
import type { NotificationConfig } from './config/notification-config.js';

export interface ApplicationOptions {
  /** Called once when the consumer has used up its attempts; the process has to end then. */
  onGiveUp: () => void;
  logger?: LoggerService;
}

/** Starts the service: HTTP answers when this returns, Kafka and MongoDB may still be missing. */
export async function startApplication(
  config: NotificationConfig,
  { onGiveUp, logger }: ApplicationOptions,
): Promise<INestApplication> {
  const app = await NestFactory.create<NestExpressApplication>(AppModule.with(config, onGiveUp), {
    abortOnError: false,
    // No operation takes a body, so none is read, and none can be wrong.
    bodyParser: false,
    ...(logger === undefined ? {} : { logger }),
  });
  app.disable('x-powered-by');
  app.disable('etag'); // answers are not stored, so there is nothing to compare
  app.enableShutdownHooks();
  (app.getHttpServer() as Server).keepAliveTimeout = config.http.keepAliveMs;
  await app.listen(config.http.port);
  return app;
}
