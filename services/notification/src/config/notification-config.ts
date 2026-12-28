/** Everything that differs between environments. README.md describes the variables. */
export interface NotificationConfig {
  http: {
    port: number;
    /** How long an idle connection stays open. Has to be longer than the gateway keeps one for reuse. */
    keepAliveMs: number;
  };
  /** Whose access tokens are good, and how long loading the keys of a tenant may take. */
  identity: { tenantsFile: string; fetchTimeoutMs: number };
  mongo: { url: string; database: string; username: string; password: string; timeoutMs: number };
  schemaRegistry: { url: string; timeoutMs: number };
  consumer: {
    bootstrapServers: string[];
    groupId: string;
    topic: string;
    maxAttempts: number;
    retryBackoffMs: number;
  };
  /** How long a stopping process may take to leave the consumer group and close its connections. */
  shutdownTimeoutMs: number;
}

/** Reads the configuration. Fails with one message that names every variable that is missing or wrong. */
export function readConfig(env: Readonly<Record<string, string | undefined>>): NotificationConfig {
  const problems: string[] = [];

  const text = (name: string): string => {
    const value = env[name]?.trim() ?? '';
    if (value === '') problems.push(`${name} is not set`);
    return value;
  };
  const positiveInteger = (name: string, fallback?: number): number => {
    const value = env[name]?.trim() ?? '';
    if (value === '' && fallback !== undefined) return fallback;
    if (!/^[1-9]\d{0,8}$/.test(value)) problems.push(`${name} must be a whole number from 1 to 999999999`);
    return Number(value);
  };

  const config: NotificationConfig = {
    http: {
      port: positiveInteger('NOTIFICATION_HTTP_PORT'),
      keepAliveMs: positiveInteger('NOTIFICATION_HTTP_KEEP_ALIVE_MS', 30_000),
    },
    identity: {
      tenantsFile: text('WALLETPLATFORM_TENANTS_FILE'),
      fetchTimeoutMs: positiveInteger('NOTIFICATION_IDENTITY_FETCH_TIMEOUT_MS', 2000),
    },
    mongo: {
      url: text('NOTIFICATION_DB_URL'),
      database: text('NOTIFICATION_DB_NAME'),
      username: text('NOTIFICATION_DB_APP_USERNAME'),
      password: text('NOTIFICATION_DB_APP_PASSWORD'),
      timeoutMs: positiveInteger('NOTIFICATION_MONGO_TIMEOUT_MS', 2000),
    },
    schemaRegistry: {
      url: text('SCHEMA_REGISTRY_URL'),
      timeoutMs: positiveInteger('NOTIFICATION_SCHEMA_REGISTRY_TIMEOUT_MS', 2000),
    },
    consumer: {
      bootstrapServers: text('KAFKA_BOOTSTRAP_SERVERS').split(','),
      groupId: text('NOTIFICATION_CONSUMER_GROUP'),
      topic: text('NOTIFICATION_CONSUMER_TOPIC'),
      maxAttempts: positiveInteger('NOTIFICATION_CONSUMER_MAX_ATTEMPTS', 5),
      retryBackoffMs: positiveInteger('NOTIFICATION_CONSUMER_RETRY_BACKOFF_MS', 1000),
    },
    shutdownTimeoutMs: positiveInteger('NOTIFICATION_SHUTDOWN_TIMEOUT_MS', 5000),
  };
  if (problems.length > 0) throw new Error(`invalid configuration: ${problems.join('; ')}`);
  return config;
}
