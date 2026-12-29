'use client';

import { useLocale } from 'next-intl';
import { Link, usePathname } from '../i18n/navigation';

// Each language is named in itself, for the reader who does not know the current one.
const LANGUAGES = [
  { locale: 'vi', name: 'Tiếng Việt' },
  { locale: 'en', name: 'English' },
] as const;

export function LanguageSwitch({ label }: { label: string }) {
  const current = useLocale();
  const path = usePathname();
  return (
    <nav aria-label={label} className="languages">
      {LANGUAGES.map(({ locale, name }) => (
        <Link
          key={locale}
          href={path}
          locale={locale}
          lang={locale}
          prefetch={false}
          aria-current={locale === current ? 'true' : undefined}
        >
          {name}
        </Link>
      ))}
    </nav>
  );
}
