'use client';

import { useLocale, useTranslations } from 'next-intl';
import { usePathname } from '../i18n/navigation';
import { localePath } from '../i18n/routing';

/**
 * The pages of a signed-in user. Not with Link: a plain link loads the page from the server each time, so that no
 * balance and no form of an earlier visit comes out of the memory of the browser.
 */
export function PageLinks() {
  const t = useTranslations('pages');
  const locale = useLocale();
  const current = usePathname();
  return (
    <nav aria-label={t('label')} className="pages">
      {(['wallet', 'transfer', 'notifications'] as const).map((page) => (
        <a key={page} href={localePath(locale, `/${page}`)} aria-current={current === `/${page}` ? 'page' : undefined}>
          {t(page)}
        </a>
      ))}
    </nav>
  );
}
