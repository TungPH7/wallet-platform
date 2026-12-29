import { createElement } from 'react';
import { expect, test, vi } from 'vitest';
import { messages, request } from '../../../../test/next-request';
import { LOCALES, render } from '../../../../test/signed-in-user';
import { rememberSent, reopened } from './sent-forms';
import type { TransferFormState } from './state';
import { TransferForm } from './transfer-form';

vi.mock('next/headers', () => import('../../../../test/next-request'));
vi.mock('next-intl/server', () => import('../../../../test/next-request'));

const fresh = (idempotencyKey: string): TransferFormState => ({
  values: { idempotencyKey, currency: 'VND', toWalletNumber: '', amount: '', note: '' },
  unresolved: false,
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
