import { createElement } from 'react';
import { expect, test, vi } from 'vitest';
import { messages, request } from '../../../../test/next-request';
import { LOCALES, render } from '../../../../test/signed-in-user';
import { forgetSettled, rememberSent, reopened } from './sent-forms';
import type { TransferFormState } from './state';
import { TransferForm } from './transfer-form';

vi.mock('next/headers', () => import('../../../../test/next-request'));
vi.mock('next-intl/server', () => import('../../../../test/next-request'));

const fresh = (idempotencyKey: string): TransferFormState => ({
  values: { idempotencyKey, currency: 'VND', toWalletNumber: '', amount: '', note: '' },
  unresolved: false,
});

const send = (idempotencyKey: string): TransferFormState['values'] => {
  const values = { idempotencyKey, currency: 'VND', toWalletNumber: '0123456789', amount: '1000', note: '' };
  const form = new FormData();
  for (const [name, value] of Object.entries(values)) form.set(name, value);
  rememberSent(form);
  return values;
};

test('aFormIsForgottenOnceItsOutcomeIsKnown_IT16', () => {
  const known: [string, Partial<TransferFormState>][] = [
    ['a wrong field, nothing sent to the ledger', { errors: { amount: 'text' }, refused: true }],
    ['a refusal of the ledger with no attempt open', { message: 'text', refused: true }],
    ['the key of another transfer', { message: 'text', refused: true, keyUsed: true }],
  ];
  for (const [what, answer] of known) {
    const values = send('settled');
    forgetSettled({ values, unresolved: false, ...answer });
    expect(reopened(fresh('settled')), what).toEqual(fresh('settled'));
    const html = render(createElement(TransferForm, { initial: fresh('settled') }));
    expect(html, what).not.toContain(messages[request.locale].transfer.unresolved);
  }
});

test('aFormIsRememberedWhileItsOutcomeIsOpen_IT16', () => {
  // No answer yet, or one that never comes.
  const values = send('open');
  expect(reopened(fresh('open'))).toEqual({ values, unresolved: true });
  // An answer that leaves it open, then a refusal of a later attempt.
  forgetSettled({ values, unresolved: true });
  forgetSettled({ values, unresolved: true, refused: true });
  expect(reopened(fresh('open')).unresolved).toBe(true);
  // The answer to another form.
  forgetSettled(fresh('one more'));
  expect(reopened(fresh('open')).unresolved).toBe(true);
  // Refused with nothing open, then sent again without an answer.
  forgetSettled({ values, unresolved: false, refused: true });
  send('open');
  expect(reopened(fresh('open'))).toEqual({ values, unresolved: true });
});

test('aFormThatWasSentComesBackAsUnresolvedWithItsFields_IT16', () => {
  const sent = new FormData();
  const values = {
    idempotencyKey: 'sent',
    currency: 'VND',
    toWalletNumber: '0123456789',
    amount: '1000',
    note: 'ghi chú',
  };
  for (const [name, value] of Object.entries(values)) sent.set(name, value);

  rememberSent(sent);

  // The page still holds the empty form that the server made. error.tsx brings that one back.
  expect(reopened(fresh('sent'))).toEqual({ values, unresolved: true });
  for (const locale of LOCALES) {
    request.locale = locale;
    const html = render(createElement(TransferForm, { initial: fresh('sent') }));
    expect(html).toContain(messages[locale].transfer.unresolved);
    expect(html).toContain('name="unresolved" value="true"');
    expect(html).toContain('value="0123456789"');
  }
});

test('aFormThatWasNotSentOpensAsItIs', () => {
  expect(reopened(fresh('another'))).toEqual(fresh('another'));
});
