import { messageFor } from '@wallet-platform/platform-support';
import { expect, test, vi } from 'vitest';
import { problem } from '../../../../test/fake-gateway';
import { messages, request } from '../../../../test/next-request';
import { LOCALES, render, signedInUser, textOf, WALLET } from '../../../../test/signed-in-user';
import { rememberReceipt } from '../../../auth/receipts';
import WalletPage from './page';

vi.mock('next/headers', () => import('../../../../test/next-request'));
vi.mock('next-intl/server', () => import('../../../../test/next-request'));

const user = signedInUser();

const wallet = async (transfer?: string): Promise<string> =>
  render(await WalletPage({ searchParams: Promise.resolve({ transfer }) }));

const TRANSFER = {
  transferId: '7a1c0c3e-2f0b-4a52-9f43-0f2b7f0f8a11',
  amount: 150_000,
  currency: 'VND',
  fromWalletNumber: WALLET.walletNumber,
  toWalletNumber: '0123456789',
  createdAt: '2026-12-29T03:04:05.123456Z',
};

test('walletPageShowsBalanceFormattedForLocale_IT03', async () => {
  user.gateway.answer = () => ({ status: 200, body: WALLET });

  expect(textOf(await wallet())).toContain('1.000.000 ₫');
  request.locale = 'en';
  const english = textOf(await wallet());

  expect(english).toContain('₫1,000,000');
  expect(english).toContain(WALLET.walletNumber);
  expect(user.gateway.requests.map(({ method, path }) => `${method} ${path}`)).toEqual(
    Array(2).fill('GET /v1/wallets/me'),
  );
});

test('theLargestBalanceIsNotRounded', async () => {
  user.gateway.answer = () => ({ status: 200, body: { ...WALLET, balance: 9007199254740991 } });
  expect(textOf(await wallet())).toContain('9.007.199.254.740.991 ₫');

  // JSON.parse would make another number of this one.
  user.gateway.answer = () => ({
    status: 200,
    body: '{"walletNumber":"0987654321","currency":"VND","balance":9007199254740993}',
  });
  const html = await wallet();
  expect(html).toContain(messageFor('INTERNAL_ERROR', 'vi'));
  expect(html).not.toMatch(/9[.]007/);
});

test('theReceiptOfATransferIsShownOnlyToTheSessionThatMadeIt', async () => {
  user.gateway.answer = () => ({ status: 200, body: WALLET });
  await rememberReceipt(TRANSFER, false);

  expect(textOf(await wallet(TRANSFER.transferId))).toMatch(/Đã chuyển 150\.000 ₫ tới ví 0123456789 .*10:04/);
  request.locale = 'en';
  expect(textOf(await wallet(TRANSFER.transferId))).toMatch(/₫150,000 .*0123456789/);
  // The address alone proves nothing: anyone can write a link.
  for (const other of [undefined, '', 'made-up']) expect(await wallet(other)).not.toContain('role="status"');
  request.cookies.clear();
  await expect(wallet(TRANSFER.transferId)).rejects.toMatchObject({ digest: expect.stringContaining('/auth/login') });
});

test('aRepeatedTransferIsSaidToHaveBeenMadeOnce', async () => {
  user.gateway.answer = () => ({ status: 200, body: WALLET });
  await rememberReceipt(TRANSFER, false);
  expect(await wallet(TRANSFER.transferId)).not.toContain(messages.vi.wallet.madeOnce);

  await rememberReceipt(TRANSFER, true);

  expect(await wallet(TRANSFER.transferId)).toContain(messages.vi.wallet.madeOnce);
});

test('aFailureShowsItsTextAndNoBalance', async () => {
  for (const locale of LOCALES) {
    request.locale = locale;
    user.gateway.answer = () => problem(404, 'WALLET_NOT_FOUND');
    const html = await wallet();
    expect(html).toContain(messageFor('WALLET_NOT_FOUND', locale));
    expect(html).not.toMatch(/₫|raw|WALLET_NOT_FOUND/);
  }
});

test('anExpiredLoginOffersToSignInAgain', async () => {
  user.gateway.answer = () => problem(401, 'UNAUTHENTICATED');
  expect(await wallet()).toContain('href="/auth/login?returnTo=%2Fwallet"');
});
