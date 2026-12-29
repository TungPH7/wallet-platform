import type { TransferFormState, TransferFormValues } from './state';

/**
 * What this browser tab has sent, by idempotency key. When the connection to the application breaks, error.tsx takes
 * the place of the form, and what comes back after it is the empty form that the server made at first. Written in the
 * browser only, so on the server it stays empty.
 */
const sent = new Map<string, TransferFormValues>();

export function rememberSent(form: FormData): void {
  const text = (name: keyof TransferFormValues): string => String(form.get(name) ?? '');
  const idempotencyKey = text('idempotencyKey');
  sent.set(idempotencyKey, {
    idempotencyKey,
    currency: text('currency'),
    toWalletNumber: text('toWalletNumber'),
    amount: text('amount'),
    note: text('note'),
  });
}

/** The state in which a form opens: a form that was sent before may have made its transfer. */
export function reopened(initial: TransferFormState): TransferFormState {
  const values = sent.get(initial.values.idempotencyKey);
  return values ? { values, unresolved: true } : initial;
}
