/** The fields of the form, as the user typed them. */
export interface TransferFormValues {
  /** Made when the form opens. Sending the form again sends it again, so the ledger makes one transfer at most. */
  idempotencyKey: string;
  currency: string;
  toWalletNumber: string;
  amount: string;
  note: string;
}

/** What the form shows. The texts are in the language of the request that they answer. */
export interface TransferFormState {
  values: TransferFormValues;
  /** One text for each field that must be corrected. Nothing was sent to the ledger. */
  errors?: Partial<Record<'toWalletNumber' | 'amount' | 'note', string>>;
  /** Why the transfer was not confirmed. */
  message?: string;
  /** An attempt with this key may have been written by the ledger, or may still be. */
  unresolved: boolean;
  /** The last attempt was certainly not made. With `unresolved`, the open one is an attempt before it. */
  refused?: boolean;
  /** Another transfer holds the key, so this form can never succeed. */
  keyUsed?: boolean;
}
