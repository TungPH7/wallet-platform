/** The kind of a notification. The user interface builds the sentence from it and the parameters. */
export type NotificationType = 'TRANSFER_RECEIVED';

export interface Notification {
  /** The id of the event it was made from; one event makes one notification. */
  id: string;
  tenantId: string;
  /** The `sub` claim of the user who sees it. */
  recipientSubject: string;
  type: NotificationType;
  /** In the smallest unit of the currency; a safe integer. */
  amount: number;
  currency: string;
  fromWalletNumber: string;
  /** When the transfer was recorded, not when the notification was stored. */
  createdAt: Date;
}
