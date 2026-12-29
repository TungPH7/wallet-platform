'use server';

import { getLocale } from 'next-intl/server';
import { headers } from 'next/headers';
import { redirect } from 'next/navigation';
import { isTransfer } from '../../../api/answers';
import { callApi, errorText } from '../../../api/call-api';
import type { TransferRequest } from '../../../api/generated/wallet-ledger';
import { rememberReceipt } from '../../../auth/receipts';
import { localePath } from '../../../i18n/routing';
import { assertSameOrigin } from '../../../security/origin';
import type { TransferFormState, TransferFormValues } from './state';

const LARGEST_AMOUNT = BigInt(Number.MAX_SAFE_INTEGER);
const LONGEST_NOTE = 140;

/**
 * Sends the transfer of the form, once for each idempotency key however often it is called (decision 0036). Ends with
 * a redirect to the balance after a success; otherwise returns what the form shows next.
 *
 * `previous` is the answer before this one. The fields can be older than it: two submits at one instant send the same
 * fields. So an attempt that it calls open stays open, with its key, whatever the fields say.
 */
export async function submitTransfer(formData: FormData, previous?: TransferFormState): Promise<TransferFormState> {
  assertSameOrigin({ headers: await headers() });
  const locale = await getLocale();
  const open = previous?.unresolved ? previous.values : undefined;
  const values = { ...valuesOf(formData), ...(open && { idempotencyKey: String(open.idempotencyKey) }) };
  const earlierAttempt = open !== undefined || formData.get('unresolved') === 'true';

  const wrong = Object.entries(wrongFields(values));
  if (wrong.length > 0) {
    const errors = Object.fromEntries(wrong.map(([field, code]) => [field, errorText(code, locale)]));
    return { values, errors, unresolved: earlierAttempt, refused: true };
  }
  // The page always sends a good key. Another one could not even be put into a header.
  if (!/^[A-Za-z0-9_-]{1,64}$/.test(values.idempotencyKey)) {
    const code = values.idempotencyKey === '' ? 'IDEMPOTENCY_KEY_REQUIRED' : 'IDEMPOTENCY_KEY_INVALID';
    return { values, message: errorText(code, locale), unresolved: earlierAttempt, refused: true };
  }

  const answer = await callApi('/v1/transfers', isTransfer, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'Idempotency-Key': values.idempotencyKey },
    body: JSON.stringify(transferRequest(values)),
  });
  if (answer.ok) {
    await rememberReceipt(answer.data, answer.status === 200);
    redirect(`${localePath(locale, '/wallet')}?${new URLSearchParams({ transfer: answer.data.transferId })}`);
  }

  const { status, code = '' } = answer;
  // Only a 4xx says that this attempt was refused. After any other answer it may have been written.
  const refused = status >= 400 && status < 500;
  // The key is taken, so what became of the attempts of this form is known. No other refusal tells that: the ledger
  // finds a key only once its transfer is committed, and an attempt before this one can still be at work.
  const keyUsed = code === 'IDEMPOTENCY_KEY_REUSED';
  return {
    values,
    message: errorText(code, locale),
    unresolved: !keyUsed && (!refused || earlierAttempt),
    refused,
    keyUsed,
  };
}

/**
 * submitTransfer in the form that useActionState wants. The previous state comes from the browser, as the fields do. It
 * can only add a warning or name the key, and the ledger is the one that keeps a key to one transfer.
 */
export async function submitTransferForm(previous: TransferFormState, formData: FormData): Promise<TransferFormState> {
  return submitTransfer(formData, previous);
}

function valuesOf(formData: FormData): TransferFormValues {
  const text = (name: keyof TransferFormValues): string => {
    const value = formData.get(name);
    return typeof value === 'string' ? value : '';
  };
  return {
    idempotencyKey: text('idempotencyKey'),
    currency: text('currency'),
    toWalletNumber: text('toWalletNumber').trim(),
    amount: text('amount').trim(),
    note: text('note'),
  };
}

/** The rules of the ledger for what a user types. The text is compared, never turned into a number that could round. */
function wrongFields({ toWalletNumber, amount, note }: TransferFormValues): Record<string, string> {
  return {
    ...(!/^[0-9]{10}$/.test(toWalletNumber) && { toWalletNumber: 'INVALID_WALLET_NUMBER' }),
    ...(!(/^[1-9][0-9]{0,15}$/.test(amount) && BigInt(amount) <= LARGEST_AMOUNT) && { amount: 'INVALID_AMOUNT' }),
    // Characters, as the ledger counts them. The length of a string counts an emoji twice.
    ...([...note].length > LONGEST_NOTE && { note: 'INVALID_NOTE' }),
  };
}

function transferRequest({ toWalletNumber, amount, currency, note }: TransferFormValues): TransferRequest {
  // Exact: wrongFields() lets nothing beyond the largest safe integer pass.
  return { toWalletNumber, amount: Number(amount), currency, ...(note.trim() !== '' && { note }) };
}
