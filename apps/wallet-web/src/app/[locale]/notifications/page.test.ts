import { messageFor } from '@wallet-platform/platform-support';
import { expect, test, vi } from 'vitest';
import { problem } from '../../../../test/fake-gateway';
import { messages, request } from '../../../../test/next-request';
import { LOCALES, render, signedInUser, textOf } from '../../../../test/signed-in-user';
import NotificationsPage from './page';

vi.mock('next/headers', () => import('../../../../test/next-request'));
vi.mock('next-intl/server', () => import('../../../../test/next-request'));

const user = signedInUser();

const RECEIVED = {
  id: 'n-1',
  type: 'TRANSFER_RECEIVED',
  amount: 150_000,
  currency: 'VND',
  fromWalletNumber: '0123456789',
  createdAt: '2026-12-29T03:04:05.123Z',
};

const notifications = async (): Promise<string> => render(await NotificationsPage());

test('notificationsPageRendersTransferReceivedFromParameters_IT05', async () => {
  user.gateway.answer = () => ({ status: 200, body: { items: [RECEIVED] } });

  const vietnamese = await notifications();
  expect(textOf(vietnamese)).toContain('Bạn đã nhận 150.000 ₫ từ ví 0123456789.');
  expect(vietnamese).toMatch(/<time dateTime="2026-12-29T03:04:05.123Z">[^<]*10:04[^<]*<\/time>/i);

  request.locale = 'en';
  expect(textOf(await notifications())).toContain('You received ₫150,000 from wallet 0123456789.');
  expect(user.gateway.requests[0]).toMatchObject({ method: 'GET', path: '/v1/notifications' });
});

test('emptyNotificationsShowsEmptyState', async () => {
  user.gateway.answer = () => ({ status: 200, body: { items: [] } });
  for (const locale of LOCALES) {
    request.locale = locale;
    const html = await notifications();
    expect(html).toContain(messages[locale].notifications.empty);
    expect(html).not.toContain('<li');
  }
});

test('aNewKindOfNotificationIsShownWithoutItsRawName', async () => {
  user.gateway.answer = () => ({ status: 200, body: { items: [{ ...RECEIVED, type: 'SOMETHING_NEW' }, RECEIVED] } });

  const html = await notifications();

  expect(html).toContain(messages.vi.notifications.other);
  expect(html).not.toContain('SOMETHING_NEW');
  expect(html.match(/<li/g)).toHaveLength(2);
});

test('aFailureIsNotShownAsAnEmptyList', async () => {
  for (const answer of [problem(503, 'UPSTREAM_UNAVAILABLE'), { status: 200, body: { items: [{ id: 1 }] } }]) {
    user.gateway.answer = () => answer;
    const html = await notifications();
    expect(html).toContain('role="alert"');
    expect(html).not.toContain(messages.vi.notifications.empty);
  }
  expect(await notifications()).toContain(messageFor('INTERNAL_ERROR', 'vi'));
});
