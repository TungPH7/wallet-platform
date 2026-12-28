import { createServer } from 'node:net';
import type { AddressInfo } from 'node:net';
import { readFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { create, type MessageInitShape, toBinary } from '@bufbuild/protobuf';
import { timestampNow } from '@bufbuild/protobuf/wkt';
import { KafkaJS } from '@confluentinc/kafka-javascript';
import type { LoggerService } from '@nestjs/common';
import { TransferCompletedSchema } from '@wallet-platform/contracts-events';
import { containerImage } from '@wallet-platform/test-support';
import { MongoClient } from 'mongodb';
import {
  GenericContainer,
  getContainerRuntimeClient,
  Network,
  type StartedNetwork,
  type StartedTestContainer,
  Wait,
} from 'testcontainers';

const SECOND = 1000;
/** Each container is healthy within seconds; the rest is for a machine that is busy with other work. */
const CONTAINER_START_MS = 120 * SECOND;
/** Four containers started one after the other, after their images are downloaded, which CI does on every run. */
export const ENVIRONMENT_START_MS = 300 * SECOND + 4 * CONTAINER_START_MS;

/** The topic that deploy/kafka/create-topics.sh makes and contracts/registry/register-schemas.sh registers. */
export const PLATFORM_TOPIC = 'wallet.transfer-completed.v1';
export const DATABASE = 'notification';
export const APP_USERNAME = 'notification_app';
export const APP_PASSWORD = 'app-password-of-the-tests';
const ROOT_PASSWORD = 'root-password-of-the-tests';

const repositoryPath = (path: string): string => fileURLToPath(new URL(`../../../${path}`, import.meta.url));

export async function freePort(): Promise<number> {
  const server = createServer();
  await new Promise<void>((resolve) => server.listen(0, resolve));
  const { port } = server.address() as AddressInfo;
  await new Promise((resolve) => server.close(resolve));
  return port;
}

async function run(container: StartedTestContainer, script: string, environment: Record<string, string>) {
  const { exitCode, output } = await container.exec(['bash', script], { env: environment });
  if (exitCode !== 0) throw new Error(`${script} failed: ${output}`);
}

/** One proxy of Toxiproxy (https://github.com/Shopify/toxiproxy#http-api) between the service and a dependency. */
export class DependencyProxy {
  constructor(
    private readonly api: string,
    readonly port: number,
  ) {}

  /** Every answer of the dependency arrives this much later, on open connections too. */
  async delayAnswers(delayMs: number): Promise<void> {
    await this.call('/toxics', {
      name: 'delay',
      type: 'latency',
      stream: 'downstream',
      attributes: { latency: delayMs },
    });
  }

  /** Closes every connection and accepts no new one. */
  async disconnect(): Promise<void> {
    await this.call('', { enabled: false });
  }

  /** Ends the delay and the disconnection. */
  async reset(): Promise<void> {
    await fetch(`${this.api}/toxics/delay`, { method: 'DELETE' });
    await this.call('', { enabled: true });
  }

  private async call(path: string, body: unknown): Promise<void> {
    const response = await fetch(this.api + path, { method: 'POST', body: JSON.stringify(body) });
    if (!response.ok) throw new Error(`Toxiproxy: ${response.status} ${await response.text()}`);
  }
}

/** MongoDB with the account and the indexes that the script of the slice makes, as `mongodb` in the network. */
export function startMongo(network: StartedNetwork): Promise<StartedTestContainer> {
  return (
    new GenericContainer(containerImage('MONGO_IMAGE'))
      .withNetwork(network)
      .withNetworkAliases('mongodb')
      .withCommand(['--wiredTigerCacheSizeGB', '0.25'])
      .withEnvironment({
        MONGO_INITDB_ROOT_USERNAME: 'root',
        MONGO_INITDB_ROOT_PASSWORD: ROOT_PASSWORD,
        NOTIFICATION_DB_APP_PASSWORD: APP_PASSWORD,
      })
      .withCopyDirectoriesToContainer([
        { source: repositoryPath('deploy/mongodb/init'), target: '/docker-entrypoint-initdb.d' },
      ])
      // The first time is the temporary server that runs the init scripts.
      .withWaitStrategy(Wait.forLogMessage(/Waiting for connections/, 2))
      .withStartupTimeout(CONTAINER_START_MS)
      .start()
  );
}

/** Connected as root. */
export const rootClient = (port: number): MongoClient =>
  new MongoClient(`mongodb://127.0.0.1:${port}`, {
    auth: { username: 'root', password: ROOT_PASSWORD },
    directConnection: true,
  });

/** Toxiproxy in the network. `proxy` listens on one of the ports 8666 to 8668 for a dependency. */
export async function startToxiproxy(network: StartedNetwork) {
  const toxiproxy = await new GenericContainer(containerImage('LATENCY_PROXY_IMAGE'))
    .withNetwork(network)
    .withExposedPorts(8474, 8666, 8667, 8668)
    .withWaitStrategy(Wait.forHttp('/version', 8474))
    .withStartupTimeout(CONTAINER_START_MS)
    .start();
  const api = `http://${toxiproxy.getHost()}:${toxiproxy.getMappedPort(8474)}/proxies`;
  const proxy = async (name: string, port: number, upstream: string): Promise<DependencyProxy> => {
    const body = JSON.stringify({ name, listen: `0.0.0.0:${port}`, upstream, enabled: true });
    const response = await fetch(api, { method: 'POST', body });
    if (!response.ok) throw new Error(`Toxiproxy: ${await response.text()}`);
    return new DependencyProxy(`${api}/${name}`, toxiproxy.getMappedPort(port));
  };
  return { toxiproxy, proxy };
}

/** Kafka, the schema registry and MongoDB, set up by the scripts of the slice, the last two behind a proxy. */
export class Environment {
  private readonly topics = new Set<string>();

  private constructor(
    private readonly containers: StartedTestContainer[],
    private readonly network: { stop(): Promise<unknown> },
    private readonly mongo: StartedTestContainer,
    readonly kafkaAddress: string,
    private readonly registryUrl: string,
    readonly mongoProxy: DependencyProxy,
    readonly registryProxy: DependencyProxy,
    readonly admin: KafkaJS.Admin,
    readonly producer: KafkaJS.Producer,
    /** Connected as root, through a proxy that is never slow or closed. */
    private readonly rootClient: () => MongoClient,
  ) {}

  static async start(): Promise<Environment> {
    process.env.RYUK_CONTAINER_IMAGE = containerImage('RYUK_IMAGE');
    const network = await new Network().start();
    const kafkaPort = await freePort();
    const kafka = await new GenericContainer(containerImage('KAFKA_IMAGE'))
      .withNetwork(network)
      .withNetworkAliases('kafka')
      // The broker tells its clients its address, so the port on the host has to be known before the start.
      .withExposedPorts({ container: 29092, host: kafkaPort })
      .withEnvironment({
        KAFKA_NODE_ID: '1',
        KAFKA_PROCESS_ROLES: 'broker,controller',
        KAFKA_CONTROLLER_QUORUM_VOTERS: '1@localhost:9093',
        KAFKA_CONTROLLER_LISTENER_NAMES: 'CONTROLLER',
        KAFKA_LISTENERS: 'INTERNAL://:9092,EXTERNAL://:29092,CONTROLLER://localhost:9093',
        KAFKA_ADVERTISED_LISTENERS: `INTERNAL://kafka:9092,EXTERNAL://127.0.0.1:${kafkaPort}`,
        KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: 'INTERNAL:PLAINTEXT,EXTERNAL:PLAINTEXT,CONTROLLER:PLAINTEXT',
        KAFKA_INTER_BROKER_LISTENER_NAME: 'INTERNAL',
        KAFKA_AUTO_CREATE_TOPICS_ENABLE: 'false',
        KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: '1',
        KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: '1',
        KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: '1',
        // The default holds the first member of a group back for three seconds, in every test.
        KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS: '0',
        KAFKA_HEAP_OPTS: '-Xms256m -Xmx512m',
      })
      .withCopyFilesToContainer([
        { source: repositoryPath('deploy/kafka/create-topics.sh'), target: '/opt/create-topics.sh' },
      ])
      .withWaitStrategy(Wait.forLogMessage(/Kafka Server started/))
      .withStartupTimeout(CONTAINER_START_MS)
      .start();
    await run(kafka, '/opt/create-topics.sh', { KAFKA_BOOTSTRAP_SERVERS: 'kafka:9092' });

    const registry = await new GenericContainer(containerImage('SCHEMA_REGISTRY_IMAGE'))
      .withNetwork(network)
      .withNetworkAliases('registry')
      .withExposedPorts(8081)
      .withEnvironment({
        SCHEMA_REGISTRY_HOST_NAME: 'registry',
        SCHEMA_REGISTRY_LISTENERS: 'http://0.0.0.0:8081',
        SCHEMA_REGISTRY_KAFKASTORE_BOOTSTRAP_SERVERS: 'kafka:9092',
        SCHEMA_REGISTRY_KAFKASTORE_TOPIC_REPLICATION_FACTOR: '1',
        SCHEMA_REGISTRY_HEAP_OPTS: '-Xms64m -Xmx256m',
      })
      .withCopyDirectoriesToContainer([{ source: repositoryPath('contracts'), target: '/opt/contracts' }])
      .withWaitStrategy(Wait.forHttp('/subjects', 8081))
      .withStartupTimeout(CONTAINER_START_MS)
      .start();
    await run(registry, '/opt/contracts/registry/register-schemas.sh', {
      SCHEMA_REGISTRY_URL: 'http://localhost:8081',
    });

    const mongo = await startMongo(network);
    const { toxiproxy, proxy } = await startToxiproxy(network);
    const mongoProxy = await proxy('mongodb', 8666, 'mongodb:27017');
    const registryProxy = await proxy('registry', 8667, 'registry:8081');
    // Always open. The port that Docker gives MongoDB itself changes when the container starts again.
    const rootProxy = await proxy('mongodb-root', 8668, 'mongodb:27017');

    const kafkaAddress = `127.0.0.1:${kafkaPort}`;
    const client = new KafkaJS.Kafka({ kafkaJS: { brokers: [kafkaAddress], logLevel: KafkaJS.logLevel.ERROR } });
    const admin = client.admin();
    const producer = client.producer({ kafkaJS: { allowAutoTopicCreation: false } });
    await admin.connect();
    await producer.connect();

    return new Environment(
      [toxiproxy, mongo, registry, kafka],
      network,
      mongo,
      kafkaAddress,
      `http://${registry.getHost()}:${registry.getMappedPort(8081)}`,
      mongoProxy,
      registryProxy,
      admin,
      producer,
      () => rootClient(rootProxy.port),
    );
  }

  /** A topic of its own for a test, with one partition, so that "the next message" has a meaning. */
  async newTopic(): Promise<string> {
    const topic = `test.${crypto.randomUUID()}`;
    await this.admin.createTopics({ topics: [{ topic, numPartitions: 1 }] });
    await this.schemaId(topic);
    return topic;
  }

  /** The id of the event schema under the subject of the topic, which is registered when it is not there. */
  private async schemaId(topic: string): Promise<number> {
    const file = 'contracts/events/walletplatform/wallet/v1/transfer_completed.proto';
    const id = await this.register(topic, 'PROTOBUF', await readFile(repositoryPath(file), 'utf8'));
    this.topics.add(topic);
    return id;
  }

  /** Registers an Avro schema under the subject of a topic, beside the event schema. Gives its id. */
  async registerAvroSchema(topic: string): Promise<number> {
    const response = await fetch(`${this.registryUrl}/config/${topic}-value`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/vnd.schemaregistry.v1+json' },
      body: JSON.stringify({ compatibility: 'NONE' }),
    });
    if (!response.ok) throw new Error(`schema registry: ${await response.text()}`);
    return this.register(topic, 'AVRO', '"string"');
  }

  private async register(topic: string, schemaType: string, schema: string): Promise<number> {
    const response = await fetch(`${this.registryUrl}/subjects/${topic}-value/versions?normalize=true`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/vnd.schemaregistry.v1+json' },
      body: JSON.stringify({ schemaType, schema }),
    });
    if (!response.ok) throw new Error(`schema registry: ${await response.text()}`);
    return ((await response.json()) as { id: number }).id;
  }

  /** Publishes an event as wallet-ledger does: in the frame of the registry. Returns the event. */
  async publish(topic: string, fields: MessageInitShape<typeof TransferCompletedSchema> = {}) {
    const event = transferCompleted(fields);
    const frame = Buffer.alloc(6); // zero byte, schema id, and a zero for "the first message of the schema"
    frame.writeInt32BE(await this.schemaId(topic), 1);
    await this.publishBytes(topic, Buffer.concat([frame, toBinary(TransferCompletedSchema, event)]));
    return event;
  }

  async publishBytes(topic: string, value: Buffer): Promise<void> {
    await this.producer.send({ topic, messages: [{ key: 'key', value }] });
  }

  /** The committed offset of the group in partition 0, or undefined when it has none. */
  async committedOffset(groupId: string, topic: string): Promise<number | undefined> {
    const [offsets] = await this.admin.fetchOffsets({ groupId, topics: [{ topic, partitions: [0] }] });
    const offset = Number(offsets?.partitions[0]?.offset ?? -1);
    return offset < 0 ? undefined : offset;
  }

  /** What is stored, read as root. */
  async storedNotifications(filter: Record<string, unknown>): Promise<Record<string, unknown>[]> {
    const client = this.rootClient();
    try {
      return await client.db(DATABASE).collection('notifications').find(filter).toArray();
    } finally {
      await client.close();
    }
  }

  async insertAsRoot(database: string, collection: string, document: Record<string, unknown>): Promise<void> {
    const client = this.rootClient();
    try {
      await client.db(database).collection(collection).insertOne(document);
    } finally {
      await client.close();
    }
  }

  /** Stops MongoDB; its data stays. The proxy keeps the address that the service uses. */
  async stopMongo(): Promise<void> {
    const client = await getContainerRuntimeClient();
    await client.container.getById(this.mongo.getId()).stop();
  }

  async startMongo(): Promise<void> {
    const client = await getContainerRuntimeClient();
    await client.container.getById(this.mongo.getId()).start();
  }

  async stop(): Promise<void> {
    await this.producer.disconnect();
    await this.admin.disconnect();
    for (const container of this.containers) await container.stop();
    await this.network.stop();
  }
}

export const transferCompleted = (fields: MessageInitShape<typeof TransferCompletedSchema> = {}) =>
  create(TransferCompletedSchema, {
    eventId: crypto.randomUUID(),
    tenantId: 'tenant-1',
    transferId: crypto.randomUUID(),
    fromWalletNumber: 'wallet-of-the-sender',
    toWalletNumber: 'wallet-of-the-recipient',
    senderSubject: 'sender',
    recipientSubject: 'recipient',
    amount: 150_000n,
    currency: 'VND',
    occurredAt: timestampNow(),
    ...fields,
  });

/** Keeps what the service logs. */
export class RecordingLogger implements LoggerService {
  readonly errors: string[] = [];
  readonly warnings: string[] = [];
  readonly debugs: string[] = [];
  log(): void {}
  debug(message: unknown): void {
    this.debugs.push(String(message));
  }
  error(message: unknown): void {
    this.errors.push(String(message));
  }
  warn(message: unknown): void {
    this.warnings.push(String(message));
  }
}
