'use client';

import { useTranslations } from 'next-intl';

/** Takes the place of a page that failed. The frame with its notice stays. */
export default function PageError({ reset }: { reset: () => void }) {
  const t = useTranslations('failure');
  return (
    <>
      <h1>{t('title')}</h1>
      <button type="button" onClick={reset}>
        {t('retry')}
      </button>
    </>
  );
}
