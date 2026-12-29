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
import { submitTransfer, submitTransferForm } from './actions';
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
const shown = (state: TransferFormState): string =>
  render(createElement(TransferForm, { initial: state })).replaceAll('&#x27;', "'");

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

/** Refusals that the ledger gives after it has looked for the key. */
const LEDGER_REFUSALS = [
  ['WALLET_NOT_FOUND', 404],
  ['SAME_WALLET', 422],
  ['INSUFFICIENT_FUNDS', 422],
  ['BALANCE_LIMIT_EXCEEDED', 422],
] as const;

test('aRefusalKeepsTheFormAndItsKey', async () => {
  for (const [code, status] of LEDGER_REFUSALS) {
    user.gateway.answer = () => problem(status, code);
    const state = await submitTransfer(form({ amount: '999' }));
    const html = shown(state);
    expect(state, code).toMatchObject({ unresolved: false, values: { idempotencyKey: 'key-1', amount: '999' } });
    expect(html).toContain(messageFor(code, 'vi'));
    expect(html).not.toContain(messages.vi.transfer.unresolved);
    expect(html).not.toContain(messages.vi.transfer.unresolvedEarlier);
    expect(hidden(html, 'idempotencyKey')).toBe('key-1');
  }
});

/** Sends what the page shows, with another recipient. */
const edited = (html: string): FormData =>
  form({
    toWalletNumber: '9999999999',
    idempotencyKey: hidden(html, 'idempotencyKey')!,
    unresolved: hidden(html, 'unresolved')!,
  });

test.each(LEDGER_REFUSALS)('aRefusalWithCode%sSaysNothingAboutTheAttemptBefore_IT16', async (code, status) => {
  vi.spyOn(console, 'warn').mockReturnValue();
  for (const locale of LOCALES) {
    request.locale = locale;
    const text = messages[locale].transfer;
    // The first attempt may still be on its way to the ledger, or at work there. Then the ledger does not see its key.
    user.gateway.answer = () => 'hang up';
    let html = shown(await submitTransfer(form()));

    user.gateway.answer = () => problem(status, code);
    for (let time = 0; time < 2; time++) {
      const state = await submitTransfer(edited(html));
      html = shown(state);
      expect(state.unresolved).toBe(true);
      expect(hidden(html, 'idempotencyKey')).toBe('key-1');
      expect(html).toContain(messageFor(code, locale));
      expect(html).toContain(text.unresolvedEarlier);
      expect(html).toContain(text.seeBalance);
      // That text is about the attempt just made, and this one was refused.
      expect(html).not.toContain(text.unresolved);
    }

    // Only these two answers end it.
    user.gateway.answer = () => problem(422, 'IDEMPOTENCY_KEY_REUSED');
    const closed = await submitTransfer(edited(html));
    expect(closed.unresolved).toBe(false);
    expect(shown(closed)).toContain(text.keyUsed);
    expect(shown(closed)).not.toContain(text.unresolvedEarlier);
    user.gateway.answer = ({ body }) => written(body);
    await expect(submitTransfer(edited(html))).rejects.toMatchObject({
      digest: expect.stringContaining('/wallet?transfer='),
    });
  }
});

test('noOtherAnswerEndsAnOpenOutcome_IT16', async () => {
  const { errors } = parse(readFileSync(ERROR_CODES, 'utf8')) as { errors: { code: string; status: number }[] };
  const answers = [
    ...errors.filter(({ code }) => code !== 'IDEMPOTENCY_KEY_REUSED').map(({ code, status }) => problem(status, code)),
    { status: 400, body: '' },
    { status: 201, body: '' },
    { status: 502, body: '<h1>Bad Gateway</h1>' },
  ];
  for (const answer of answers) {
    user.gateway.answer = () => answer;
    const refused = answer.status >= 400 && answer.status < 500;
    expect((await submitTransfer(form())).unresolved, JSON.stringify(answer)).toBe(!refused);
    expect((await submitTransfer(form({ unresolved: 'true' }))).unresolved, JSON.stringify(answer)).toBe(true);
  }
  // Nor does a form that was not even sent.
  for (const wrong of [{ amount: 'x' }, { idempotencyKey: '' }] as Record<string, string>[]) {
    const state = await submitTransfer(form({ unresolved: 'true', ...wrong }));
    expect(state.unresolved).toBe(true);
    expect(shown(state)).toContain(messages.vi.transfer.unresolvedEarlier);
  }
});

/** The page as the server made it, and then the answer to an attempt that was lost. */
const openAttempt = async (): Promise<TransferFormState> => {
  vi.spyOn(console, 'warn').mockReturnValue();
  user.gateway.answer = () => 'hang up';
  const { idempotencyKey, currency } = Object.fromEntries(form()) as Record<string, string>;
  const values = { idempotencyKey: idempotencyKey!, currency: currency!, toWalletNumber: '', amount: '', note: '' };
  return submitTransferForm({ values, unresolved: false }, form({ unresolved: 'false' }));
};

test('aFormThatClaimsNothingIsOpenKeepsTheWarning_IT16', async () => {
  // Two submits at one instant: the second carries the fields from before the answer to the first.
  const lost = await openAttempt();
  expect(lost.unresolved).toBe(true);

  for (const unresolved of ['false', '', 'x']) {
    let state = lost;
    for (const [code, status] of LEDGER_REFUSALS) {
      user.gateway.answer = () => problem(status, code);
      state = await submitTransferForm(state, form({ unresolved }));
      expect(state, code).toMatchObject({ unresolved: true, refused: true });
      expect(shown(state)).toContain(messages.vi.transfer.unresolvedEarlier);
    }
    // Not sent at all.
    state = await submitTransferForm(state, form({ unresolved, amount: 'x' }));
    expect(state).toMatchObject({ unresolved: true, refused: true });
  }

  // The two answers that end it.
  user.gateway.answer = () => problem(422, 'IDEMPOTENCY_KEY_REUSED');
  expect(await submitTransferForm(lost, form({ unresolved: 'false' }))).toMatchObject({
    unresolved: false,
    keyUsed: true,
  });
  user.gateway.answer = ({ body }) => written(body, 200);
  await expect(submitTransferForm(lost, form({ unresolved: 'false' }))).rejects.toMatchObject(succeeds);
});

test('anOpenAttemptKeepsItsKeyWhateverTheFormSends_IT15', async () => {
  const lost = await openAttempt();
  user.gateway.answer = () => problem(404, 'WALLET_NOT_FOUND');
  for (const idempotencyKey of ['another', '', 'a\nb']) {
    const state = await submitTransferForm(lost, form({ idempotencyKey }));
    expect(state).toMatchObject({ unresolved: true, values: { idempotencyKey: 'key-1' } });
  }
  expect(keysSent()).toEqual(['key-1', 'key-1', 'key-1', 'key-1']);

  // With nothing open, the key is the one of the form.
  const { values } = lost;
  await submitTransferForm({ values, unresolved: false }, form({ idempotencyKey: 'another' }));
  expect(keysSent().at(-1)).toBe('another');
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
