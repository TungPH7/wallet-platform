import { randomUUID } from 'node:crypto';
import { getFormatter, getLocale, getTranslations } from 'next-intl/server';
import { isWallet } from '../../../api/answers';
import { callApi } from '../../../api/call-api';
import { formatMoney } from '../../../i18n/money';
import { failureNotice } from '../../../ui/failure-notice';
import { TransferForm } from './transfer-form';

export default async function TransferPage() {
  const locale = await getLocale();
  const t = await getTranslations('transfer');
  const format = await getFormatter();
  const answer = await callApi('/v1/wallets/me', isWallet);
  if (!answer.ok) {
    return (
      <>
        <h1>{t('title')}</h1>
        {await failureNotice(answer, locale, '/transfer')}
      </>
    );
  }

  const { balance, currency } = answer.data;
  const values = { idempotencyKey: randomUUID(), currency, toWalletNumber: '', amount: '', note: '' };
  return (
    <>
      <h1>{t('title')}</h1>
      <p>{t('balance', { balance: formatMoney(format, balance, currency) })}</p>
      <TransferForm initial={{ values, unresolved: false }} />
    </>
  );
}
