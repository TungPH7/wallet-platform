import { expect, test } from 'vitest';
import { readConfig } from './notification-config.js';

const required = {
  NOTIFICATION_HTTP_PORT: '8080',
  WALLETPLATFORM_TENANTS_FILE: 'tenants.yaml',
  NOTIFICATION_DB_URL: 'mongodb://db:27017',
  NOTIFICATION_DB_NAME: 'notification',
  NOTIFICATION_DB_APP_USERNAME: 'app',
  NOTIFICATION_DB_APP_PASSWORD: 'secret',
  SCHEMA_REGISTRY_URL: 'http://registry:8081',
  KAFKA_BOOTSTRAP_SERVERS: 'one:9092,two:9092',
  NOTIFICATION_CONSUMER_GROUP: 'group',
  NOTIFICATION_CONSUMER_TOPIC: 'topic',
};

test('the limits have the agreed defaults', () => {
  const config = readConfig(required);

  expect(config.identity).toEqual({ tenantsFile: 'tenants.yaml', fetchTimeoutMs: 2000 });
  expect(config.mongo.timeoutMs).toBe(2000);
  expect(config.schemaRegistry.timeoutMs).toBe(2000);
  expect(config.consumer).toEqual({
    bootstrapServers: ['one:9092', 'two:9092'],
    groupId: 'group',
    topic: 'topic',
    maxAttempts: 5,
    retryBackoffMs: 1000,
  });
});

test('a variable replaces a default', () => {
  expect(readConfig({ ...required, NOTIFICATION_CONSUMER_MAX_ATTEMPTS: '3' }).consumer.maxAttempts).toBe(3);
});

test('one error names every variable that is missing or wrong, without its value', () => {
  const env = {
    ...required,
    NOTIFICATION_DB_URL: ' ',
    NOTIFICATION_MONGO_TIMEOUT_MS: '2s',
    NOTIFICATION_HTTP_PORT: '0',
  };

  expect(() => readConfig(env)).toThrow(
    'invalid configuration: NOTIFICATION_HTTP_PORT must be a whole number from 1 to 999999999; ' +
      'NOTIFICATION_DB_URL is not set; NOTIFICATION_MONGO_TIMEOUT_MS must be a whole number from 1 to 999999999',
  );
});
