import { getFormatter, getLocale, getTranslations } from 'next-intl/server';
import { isWallet } from '../../../api/answers';
import { callApi } from '../../../api/call-api';
import { receiptOf } from '../../../auth/receipts';
import { formatMoney, formatTime } from '../../../i18n/money';
import { localePath } from '../../../i18n/routing';
import { failureNotice } from '../../../ui/failure-notice';

interface Props {
  /** `transfer` is set by submitTransfer(). It names a receipt of this session and shows nothing by itself. */
  searchParams: Promise<{ transfer?: string | string[] }>;
}

export default async function WalletPage({ searchParams }: Props) {
  const { transfer } = await searchParams;
  const locale = await getLocale();
  const t = await getTranslations('wallet');
  const format = await getFormatter();
  const answer = await callApi('/v1/wallets/me', isWallet);
  const receipt = await receiptOf(transfer);

  return (
    <>
      {receipt && (
        <p role="status" className="receipt">
          {t('transferred', {
            amount: formatMoney(format, receipt.amount, receipt.currency),
            wallet: receipt.toWalletNumber,
            time: formatTime(format, receipt.createdAt),
          })}
          {receipt.repeated && ` ${t('madeOnce')}`}
        </p>
      )}
      <h1>{t('title')}</h1>
      {answer.ok ? (
        <>
          <p className="balance">{formatMoney(format, answer.data.balance, answer.data.currency)}</p>
          <p>{t('number', { wallet: answer.data.walletNumber })}</p>
          <p>
            <a className="button" href={localePath(locale, '/transfer')}>
              {t('transfer')}
            </a>
          </p>
        </>
      ) : (
        await failureNotice(answer, locale, '/wallet')
      )}
    </>
  );
}
