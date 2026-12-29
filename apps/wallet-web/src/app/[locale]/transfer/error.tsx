'use client';

import { useLocale, useTranslations } from 'next-intl';
import { localePath } from '../../../i18n/routing';

/**
 * Takes the place of the transfer page when it failed, also when the browser lost its connection while it sent the
 * form. The transfer may have been made, so this does not say that it failed. reset() brings back the same form with
 * the same key; sent-forms.ts gives it its fields and its warning again.
 */
export default function TransferError({ reset }: { reset: () => void }) {
  const t = useTranslations('transfer');
  const locale = useLocale();
  return (
    <>
      <h1>{t('title')}</h1>
      <div role="alert" className="alert">
        <p>{t('interrupted')}</p>
        <a href={localePath(locale, '/wallet')} target="_blank">
          {t('seeBalance')}
        </a>
      </div>
      <button type="button" onClick={reset}>
        {t('backToForm')}
      </button>
    </>
  );
}
