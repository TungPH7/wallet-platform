import type { TransferFormState, TransferFormValues } from './state';

/**
 * What this browser tab has sent and has no certain answer to, by idempotency key. When the connection to the
 * application breaks, error.tsx takes the place of the form, and what comes back after it is the empty form that the
 * server made at first. The Back button brings that one too. Written in the browser only, so on the server it stays
 * empty.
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

/** To be called with an answer when no later attempt is on its way. Keeps the form while its outcome is open. */
export function forgetSettled({ values, unresolved }: TransferFormState): void {
  if (!unresolved) sent.delete(values.idempotencyKey);
}

/** The state in which a form opens: a form that is still remembered may have made its transfer. */
export function reopened(initial: TransferFormState): TransferFormState {
  const values = sent.get(initial.values.idempotencyKey);
  return values ? { values, unresolved: true } : initial;
}
