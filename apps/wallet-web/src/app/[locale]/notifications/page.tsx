import { getFormatter, getLocale, getTranslations } from 'next-intl/server';
import { isNotificationList } from '../../../api/answers';
import { callApi } from '../../../api/call-api';
import { formatMoney, formatTime } from '../../../i18n/money';
import { failureNotice } from '../../../ui/failure-notice';

export default async function NotificationsPage() {
  const locale = await getLocale();
  const t = await getTranslations('notifications');
  const format = await getFormatter();
  const answer = await callApi('/v1/notifications', isNotificationList);
  if (!answer.ok) {
    return (
      <>
        <h1>{t('title')}</h1>
        {await failureNotice(answer, locale, '/notifications')}
      </>
    );
  }

  const { items } = answer.data;
  return (
    <>
      <h1>{t('title')}</h1>
      {items.length === 0 && <p>{t('empty')}</p>}
      <ul className="notifications">
        {items.map(({ id, type, amount, currency, fromWalletNumber, createdAt }) => (
          <li key={id}>
            <p>
              {type === 'TRANSFER_RECEIVED'
                ? t('transferReceived', { amount: formatMoney(format, amount, currency), wallet: fromWalletNumber })
                : t('other')}
            </p>
            <time dateTime={createdAt}>{formatTime(format, createdAt)}</time>
          </li>
        ))}
      </ul>
    </>
  );
}
