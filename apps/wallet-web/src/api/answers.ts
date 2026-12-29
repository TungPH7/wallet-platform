import type { NotificationList } from './generated/notification';
import type { Transfer, Wallet } from './generated/wallet-ledger';

// The generated types say what an answer should be; these look whether it is.

type Fields = Record<string, unknown>;

const isObject = (value: unknown): value is Fields => typeof value === 'object' && value !== null;

const isText = (value: unknown): boolean => typeof value === 'string';

/** JSON.parse rounds a whole number beyond 2^53 - 1, and money that was rounded must not be shown. */
const isMoney = ({ currency }: Fields, amount: unknown): boolean =>
  Number.isSafeInteger(amount) && typeof currency === 'string' && /^[A-Z]{3}$/.test(currency);

const isTime = (value: unknown): boolean => typeof value === 'string' && !Number.isNaN(Date.parse(value));

export const isWallet = (body: unknown): body is Wallet =>
  isObject(body) && isText(body.walletNumber) && isMoney(body, body.balance);

export const isTransfer = (body: unknown): body is Transfer =>
  isObject(body) &&
  isText(body.transferId) &&
  isText(body.toWalletNumber) &&
  isMoney(body, body.amount) &&
  isTime(body.createdAt);

export const isNotificationList = (body: unknown): body is NotificationList =>
  isObject(body) &&
  Array.isArray(body.items) &&
  body.items.every(
    (item: unknown) =>
      isObject(item) &&
      isText(item.id) &&
      isText(item.type) &&
      isText(item.fromWalletNumber) &&
      isMoney(item, item.amount) &&
      isTime(item.createdAt),
  );
