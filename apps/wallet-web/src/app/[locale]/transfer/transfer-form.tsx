'use client';

import { useLocale, useTranslations } from 'next-intl';
import { useActionState, useEffect, useState } from 'react';
import { localePath } from '../../../i18n/routing';
import { submitTransferForm } from './actions';
import { forgetSettled, rememberSent, reopened } from './sent-forms';
import type { TransferFormState } from './state';

const FIELDS = [
  { name: 'toWalletNumber', inputMode: 'numeric', required: true },
  { name: 'amount', inputMode: 'numeric', required: true },
  { name: 'note', inputMode: 'text', required: false },
] as const;

/**
 * The checks run on the server, before anything goes to the ledger. noValidate: the browser would show its own texts,
 * in its own language.
 */
export function TransferForm({ initial }: { initial: TransferFormState }) {
  const [opened] = useState(() => reopened(initial));
  const [state, send, pending] = useActionState(submitTransferForm, opened);
  const { values, errors, message, unresolved, refused, keyUsed } = state;
  useEffect(() => {
    // While an attempt is on its way, the state is still the answer to the one before. When the answer is lost,
    // error.tsx takes over and this does not run.
    if (!pending) forgetSettled(state);
  }, [state, pending]);
  const t = useTranslations('transfer');
  const locale = useLocale();

  const notice = (message || unresolved) && (
    <div role="alert" className="alert">
      {unresolved && !refused && <p>{t('unresolved')}</p>}
      {message && <p>{message}</p>}
      {unresolved && refused && <p>{t('unresolvedEarlier')}</p>}
      {keyUsed && <p>{t('keyUsed')}</p>}
      {(unresolved || keyUsed) && (
        // In a tab of its own while the outcome is open: the form with its key must stay.
        <a href={localePath(locale, '/wallet')} target={unresolved ? '_blank' : undefined}>
          {t('seeBalance')}
        </a>
      )}
    </div>
  );
  if (keyUsed) {
    return (
      <>
        {notice}
        <p>
          <a className="button" href={localePath(locale, '/transfer')}>
            {t('newForm')}
          </a>
        </p>
      </>
    );
  }

  return (
    <form
      action={send}
      onSubmit={(event) => rememberSent(new FormData(event.currentTarget))}
      noValidate
      className="transfer"
    >
      {notice}
      <input type="hidden" name="idempotencyKey" value={values.idempotencyKey} />
      <input type="hidden" name="currency" value={values.currency} />
      <input type="hidden" name="unresolved" value={String(unresolved)} />
      {FIELDS.map(({ name, inputMode, required }) => (
        <div key={name}>
          <label htmlFor={name}>{t(`fields.${name}.label`)}</label>
          <input
            id={name}
            name={name}
            type="text"
            inputMode={inputMode}
            autoComplete="off"
            required={required}
            defaultValue={values[name]}
            aria-invalid={errors?.[name] ? true : undefined}
            aria-describedby={`${name}-hint${errors?.[name] ? ` ${name}-error` : ''}`}
          />
          <small id={`${name}-hint`}>{t(`fields.${name}.hint`)}</small>
          {errors?.[name] && (
            <p id={`${name}-error`} role="alert" className="field-error">
              {errors[name]}
            </p>
          )}
        </div>
      ))}
      <button type="submit" disabled={pending}>
        {pending ? t('sending') : unresolved ? t('sendAgain') : t('send')}
      </button>
    </form>
  );
}
