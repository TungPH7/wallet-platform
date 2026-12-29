import { readFileSync } from 'node:fs';
import { type Locale, messageFor } from '@wallet-platform/platform-support';
import { createElement } from 'react';
import { expect, test, vi } from 'vitest';
import { parse } from 'yaml';
import { type GatewayAnswer, problem } from '../../../../test/fake-gateway';
import { messages, request } from '../../../../test/next-request';
import { LOCALES, render, signedInUser, textOf, WALLET } from '../../../../test/signed-in-user';
import NotificationsPage from '../notifications/page';
import WalletPage from '../wallet/page';
import { submitTransfer } from './actions';
import TransferError from './error';
import TransferPage from './page';
import type { TransferFormState } from './state';
import { TransferForm } from './transfer-form';

vi.mock('next/headers', () => import('../../../../test/next-request'));
vi.mock('next-intl/server', () => import('../../../../test/next-request'));

const user = signedInUser();

const RECIPIENT = '0123456789';
const ERROR_CODES = new URL('../../../../../../contracts/errors/error-codes.yaml', import.meta.url);

const written = (body: string, status = 201): GatewayAnswer => ({
  status,
  body: {
    ...JSON.parse(body),
    transferId: '7a1c0c3e-2f0b-4a52-9f43-0f2b7f0f8a11',
    fromWalletNumber: WALLET.walletNumber,
    createdAt: '2026-12-29T03:04:05Z',
  },
});

function form(fields: Record<string, string> = {}): FormData {
  const data = new FormData();
  const all = { idempotencyKey: 'key-1', currency: 'VND', toWalletNumber: RECIPIENT, amount: '150000', note: '' };
  for (const [name, value] of Object.entries({ ...all, ...fields })) data.set(name, value);
  return data;
}

/** The form as the page shows it after an answer. */
const shown = (state: TransferFormState): string => render(createElement(TransferForm, { initial: state }));

/** What the browser would send from this form. */
const hidden = (html: string, name: string): string | undefined =>
  new RegExp(`<input type="hidden"[^>]*name="${name}" value="([^"]*)"`).exec(html)?.[1];

const transferPage = async (): Promise<string> => render(await TransferPage());

const keysSent = (): unknown[] => user.transfers().map(({ headers }) => headers['idempotency-key']);

const succeeds = { digest: expect.stringMatching(/;\/wallet\?transfer=7a1c0c3e-[^;]*;/) };

test('theFormOpensWithTheBalanceAndAFreshKey_IT15', async () => {
  user.gateway.answer = () => ({ status: 200, body: WALLET });

  const first = await transferPage();
  const second = await transferPage();

  expect(textOf(first)).toContain('1.000.000 ₫');
  expect(hidden(first, 'currency')).toBe('VND');
  expect(hidden(first, 'idempotencyKey')).toMatch(/^[A-Za-z0-9_-]{16,64}$/);
  expect(hidden(second, 'idempotencyKey')).not.toBe(hidden(first, 'idempotencyKey'));
  // Opening the form makes no transfer.
  expect(user.transfers()).toHaveLength(0);
});

test('withoutAWalletThereIsNoForm', async () => {
  user.gateway.answer = () => problem(504, 'UPSTREAM_TIMEOUT');
  const html = await transferPage();
  expect(html).toContain(messageFor('UPSTREAM_TIMEOUT', 'vi'));
  expect(html).not.toContain('<form');
});

test('theTransferIsSentAsTyped', async () => {
  user.gateway.answer = ({ body }) => written(body);

  await expect(submitTransfer(form({ amount: ' 150000 ', toWalletNumber: ` ${RECIPIENT}` }))).rejects.toMatchObject(
    succeeds,
  );
  request.locale = 'en';
  await expect(submitTransfer(form())).rejects.toMatchObject({
    digest: expect.stringContaining(';/en/wallet?transfer='),
  });

  expect(user.transfers()[0]).toMatchObject({
    path: '/v1/transfers',
    headers: { 'content-type': 'application/json', 'idempotency-key': 'key-1' },
    body: `{"toWalletNumber":"${RECIPIENT}","amount":150000,"currency":"VND"}`,
  });
});

test('submitTransferFromForeignOriginIsRejected', async () => {
  user.gateway.answer = ({ body }) => written(body);
  for (const origin of ['http://evil.localhost', undefined]) {
    request.origin = origin;
    await expect(submitTransfer(form())).rejects.toMatchObject({ code: 'ORIGIN_NOT_ALLOWED' });
  }
  expect(user.gateway.requests).toHaveLength(0);
});

test('withoutASessionNothingIsSent', async () => {
  request.cookies.clear();
  await expect(submitTransfer(form())).rejects.toMatchObject({ digest: expect.stringContaining('/auth/login') });
  expect(user.gateway.requests).toHaveLength(0);
});

test('amountFieldRejectsNonIntegerBeforeSubmit', async () => {
  user.gateway.answer = ({ body }) => written(body);

  for (const amount of [
    '1.5',
    'abc',
    '0',
    '-1',
    '9007199254740992',
    '',
    '150.000',
    '1e3',
    '0x10',
    '01',
    '9'.repeat(400),
  ]) {
    const state = await submitTransfer(form({ amount }));
    expect(state.errors, amount).toEqual({ amount: messageFor('INVALID_AMOUNT', 'vi') });
    // What was typed stays, so that it can be corrected.
    expect(shown(state), amount).toMatch(new RegExp(`name="amount"[^>]*value="${amount.replaceAll('.', '[.]')}"`));
  }
  expect(user.gateway.requests).toHaveLength(0);

  await expect(submitTransfer(form({ amount: '9007199254740991' }))).rejects.toMatchObject(succeeds);
  expect(user.transfers()[0]?.body).toContain('"amount":9007199254740991,');
});

test('aWalletNumberNeedsTenDigits', async () => {
  for (const toWalletNumber of ['', '123', '01234567890', '01234 6789', '٠١٢٣٤٥٦٧٨٩']) {
    const { errors } = await submitTransfer(form({ toWalletNumber }));
    expect(errors, toWalletNumber).toEqual({ toWalletNumber: messageFor('INVALID_WALLET_NUMBER', 'vi') });
  }
  expect(user.gateway.requests).toHaveLength(0);
});

test('noteIsSentAndLimitedTo140Characters', async () => {
  user.gateway.answer = ({ body }) => written(body);

  const long = await submitTransfer(form({ note: 'ữ'.repeat(141) }));
  expect(long.errors).toEqual({ note: messageFor('INVALID_NOTE', 'vi') });
  expect(user.gateway.requests).toHaveLength(0);

  // Counted as the ledger does: an emoji is one character, though it is two in a string of JavaScript.
  for (const note of ['Tiền cà phê "sáng"', '😀'.repeat(140)]) {
    await expect(submitTransfer(form({ note }))).rejects.toMatchObject(succeeds);
    expect(JSON.parse(user.transfers().at(-1)!.body)).toMatchObject({ note });
  }
  await expect(submitTransfer(form({ note: '  ' }))).rejects.toMatchObject(succeeds);
  expect(JSON.parse(user.transfers().at(-1)!.body)).not.toHaveProperty('note');
});

test('aKeyThatIsMissingOrMalformedIsNotSent', async () => {
  for (const [idempotencyKey, code] of [
    ['', 'IDEMPOTENCY_KEY_REQUIRED'],
    ['a\nb', 'IDEMPOTENCY_KEY_INVALID'],
    ['a'.repeat(65), 'IDEMPOTENCY_KEY_INVALID'],
  ] as const) {
    expect(await submitTransfer(form({ idempotencyKey }))).toMatchObject({ message: messageFor(code, 'vi') });
  }
  expect(user.gateway.requests).toHaveLength(0);
});

test('retryAfterNetworkErrorReusesTheKey_IT16', async () => {
  vi.spyOn(console, 'warn').mockReturnValue();
  user.gateway.answer = () => 'hang up';

  const state = await submitTransfer(form({ note: 'a note' }));
  const html = shown(state);

  // It does not say that the transfer failed: it may have been written.
  expect(state.unresolved).toBe(true);
  expect(html).toContain(messages.vi.transfer.unresolved);
  expect(html).toContain(messageFor('UPSTREAM_UNAVAILABLE', 'vi'));

  user.gateway.answer = ({ body }) => written(body, 200);
  const again = form({
    note: 'a note',
    idempotencyKey: hidden(html, 'idempotencyKey')!,
    unresolved: hidden(html, 'unresolved')!,
  });
  await expect(submitTransfer(again)).rejects.toMatchObject(succeeds);

  expect(keysSent()).toEqual(['key-1', 'key-1']);
  expect(user.transfers()[1]!.body).toBe(user.transfers()[0]!.body);
});

test('everyAnswerThatLeavesTheOutcomeOpenSaysSo_IT16', async () => {
  for (const answer of [
    problem(500, 'INTERNAL_ERROR'),
    problem(503, 'DEPENDENCY_TIMEOUT'),
    problem(504, 'UPSTREAM_TIMEOUT'),
    { status: 502, body: '' },
    { status: 201, body: '' },
    { status: 200, body: { transferId: 'half an answer' } },
    { status: 302, body: '' },
  ]) {
    user.gateway.answer = () => answer;
    expect(await submitTransfer(form()), JSON.stringify(answer)).toMatchObject({
      unresolved: true,
      values: { idempotencyKey: 'key-1' },
    });
  }
});

test('aRefusalKeepsTheFormAndItsKey', async () => {
  for (const code of ['INSUFFICIENT_FUNDS', 'SAME_WALLET', 'BALANCE_LIMIT_EXCEEDED', 'WALLET_NOT_FOUND']) {
    user.gateway.answer = () => problem(422, code);
    const state = await submitTransfer(form({ amount: '999', unresolved: 'true' }));
    const html = shown(state);
    expect(state, code).toMatchObject({ unresolved: false, values: { idempotencyKey: 'key-1', amount: '999' } });
    expect(html).toContain(messageFor(code, 'vi'));
    expect(html).not.toContain(messages.vi.transfer.unresolved);
    expect(hidden(html, 'idempotencyKey')).toBe('key-1');
  }
});

test('onlyTheLedgerSettlesAnEarlierAttempt_IT16', async () => {
  // None of these says anything about the attempt before.
  for (const answer of [problem(401, 'UNAUTHENTICATED'), problem(400, 'INVALID_NOTE'), { status: 400, body: '' }]) {
    user.gateway.answer = () => answer;
    expect((await submitTransfer(form())).unresolved).toBe(false);
    expect((await submitTransfer(form({ unresolved: 'true' }))).unresolved).toBe(true);
  }
  expect((await submitTransfer(form({ unresolved: 'true', amount: 'x' }))).unresolved).toBe(true);
});

test('aKeyOfAnotherTransferClosesTheForm', async () => {
  user.gateway.answer = () => problem(422, 'IDEMPOTENCY_KEY_REUSED');
  for (const locale of LOCALES) {
    request.locale = locale;
    const html = shown(await submitTransfer(form({ unresolved: 'true' })));
    expect(html).toContain(messageFor('IDEMPOTENCY_KEY_REUSED', locale));
    expect(html).toContain(messages[locale].transfer.keyUsed);
    // Sending this form again can only be refused again.
    expect(html).not.toContain('<form');
    expect(html).toContain(locale === 'en' ? 'href="/en/transfer"' : 'href="/transfer"');
  }
});

test('apiErrorCodeIsShownInActiveLanguage_IT06', async () => {
  const { errors } = parse(readFileSync(ERROR_CODES, 'utf8')) as { errors: { code: string; status: number }[] };
  expect(errors.length).toBeGreaterThan(20);
  const everywhere = async (): Promise<string[]> => [
    shown(await submitTransfer(form())),
    await transferPage(),
    render(await WalletPage({ searchParams: Promise.resolve({}) })),
    render(await NotificationsPage()),
  ];
  const expectText = async (locale: Locale, code: string, sent: string): Promise<void> => {
    for (const html of await everywhere()) {
      expect(html.replaceAll('&#x27;', "'"), `${sent} ${locale}`).toContain(messageFor(code, locale));
      expect(html).not.toMatch(/raw title|raw detail/);
      expect(html).not.toContain(sent);
    }
  };

  for (const locale of LOCALES) {
    request.locale = locale;
    for (const { code, status } of errors) {
      user.gateway.answer = () => problem(status, code);
      await expectText(locale, code, code);
    }
    for (const code of ['A_CODE_FROM_LATER', 'constructor', '__proto__']) {
      user.gateway.answer = () => problem(422, code);
      await expectText(locale, 'INTERNAL_ERROR', code);
    }
    // Refusals of a web server in front of the application.
    for (const body of ['', '<h1>Bad Gateway</h1>', 'null', '[1]', '{"code":7}']) {
      user.gateway.answer = () => ({ status: 400, body, headers: { 'Content-Type': 'text/html' } });
      await expectText(locale, 'INTERNAL_ERROR', '<h1>Bad Gateway');
    }
  }
});

test('aLostConnectionToThisApplicationIsNotCalledAFailedTransfer', () => {
  for (const locale of LOCALES) {
    request.locale = locale;
    const html = render(createElement(TransferError, { reset: () => {} }));
    expect(html).toContain(messages[locale].transfer.interrupted);
    expect(html).toContain(locale === 'en' ? 'href="/en/wallet"' : 'href="/wallet"');
  }
});
