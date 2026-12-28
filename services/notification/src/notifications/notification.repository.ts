import { type Collection, type Db, Long, MongoClient, MongoServerError } from 'mongodb';
import type { NotificationConfig } from '../config/notification-config.js';
import { withDeadline } from '../deadline.js';
import type { Notification, NotificationType } from './notification.model.js';

interface NotificationDocument {
  _id: string;
  tenantId: string;
  recipientSubject: string;
  type: NotificationType;
  /** Written as a BSON long. The driver reads a long up to 2^53 as a number (its option promoteLongs, on by default). */
  amount: Long | number;
  currency: string;
  fromWalletNumber: string;
  createdAt: Date;
}

const COLLECTION = 'notifications';
const DUPLICATE_KEY = 11000;

/** The notifications in MongoDB. Every read names the tenant; no method crosses tenants. */
export class NotificationRepository {
  private readonly client: MongoClient;
  private readonly db: Db;
  private readonly notifications: Collection<NotificationDocument>;

  /** Opens no connection; the first operation does. */
  constructor(private readonly config: NotificationConfig['mongo']) {
    const { url, database, username, password, timeoutMs } = config;
    this.client = new MongoClient(url, {
      auth: { username, password },
      authSource: database,
      // Each limits one stage of an operation. withDeadline limits the sum of them.
      serverSelectionTimeoutMS: timeoutMs,
      connectTimeoutMS: timeoutMs,
      waitQueueTimeoutMS: timeoutMs,
      socketTimeoutMS: timeoutMs,
      // The caller decides about another attempt.
      retryWrites: false,
      retryReads: false,
    });
    this.db = this.client.db(database);
    this.notifications = this.db.collection<NotificationDocument>(COLLECTION);
  }

  /** Stores the notification. False when one with this id is there already; that one stays as it is. */
  async insertIfAbsent(notification: Notification): Promise<boolean> {
    const { id, amount, ...rest } = notification;
    try {
      await this.limited('insert into notifications', () =>
        this.notifications.insertOne(
          { _id: id, ...rest, amount: Long.fromNumber(amount) },
          // Acknowledged once it is in the journal: the Kafka offset is committed right after.
          { writeConcern: { w: 'majority', journal: true } },
        ),
      );
      return true;
    } catch (error) {
      if (error instanceof MongoServerError && error.code === DUPLICATE_KEY) return false;
      throw error;
    }
  }

  /** The notifications of one user of one tenant, newest first. */
  async listForRecipient(tenantId: string, recipientSubject: string, limit: number): Promise<Notification[]> {
    const documents = await this.limited('find in notifications', () =>
      this.notifications.find({ tenantId, recipientSubject }).sort({ createdAt: -1, _id: -1 }).limit(limit).toArray(),
    );
    return documents.map(({ _id, amount, ...rest }) => ({ id: _id, ...rest, amount: Number(amount) }));
  }

  /** Fails when MongoDB does not answer. */
  async ping(): Promise<void> {
    await this.limited('ping', () => this.db.command({ ping: 1 }));
  }

  async close(): Promise<void> {
    await this.client.close();
  }

  private limited<T>(what: string, operation: () => Promise<T>): Promise<T> {
    // An operation connects by itself only once: when MongoDB is away at that moment, every later one fails with
    // "Topology is closed". connect() tries again, and does nothing when there is a connection.
    const work = this.client.connect().then(operation);
    return withDeadline(`MongoDB, ${what}`, this.config.timeoutMs, work);
  }
}
