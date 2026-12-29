import 'server-only';
import type { Transfer } from '../api/generated/wallet-ledger';
import { currentSession } from './session';

/** What the balance page says about a transfer that was just made. */
export interface Receipt extends Pick<Transfer, 'transferId' | 'amount' | 'currency' | 'toWalletNumber' | 'createdAt'> {
  /** The ledger had written it before: the same form was sent more than once. */
  repeated: boolean;
}

/** As many tabs as can be on their way from the form to the balance page. */
const KEPT = 5;

/** Keeps the result of a transfer in the session, so that the address of a page cannot claim one. */
export async function rememberReceipt(transfer: Omit<Receipt, 'repeated'>, repeated: boolean): Promise<void> {
  const stored = (await currentSession())?.stored;
  if (!stored) return;
  const { transferId, amount, currency, toWalletNumber, createdAt } = transfer;
  const others = (stored.receipts ?? []).filter((receipt) => receipt.transferId !== transferId);
  stored.receipts = [...others, { transferId, amount, currency, toWalletNumber, createdAt, repeated }].slice(-KEPT);
}

export async function receiptOf(transferId: unknown): Promise<Receipt | undefined> {
  return (await currentSession())?.stored.receipts?.find((receipt) => receipt.transferId === transferId);
}
