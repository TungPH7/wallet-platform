import type { Locale } from '@wallet-platform/platform-support';
import { defineRouting } from 'next-intl/routing';

const locales = ['vi', 'en'] as const satisfies readonly Locale[];

/** `/` is Vietnamese and `/en` is English. The address alone decides, not the settings of the browser. */
export const routing = defineRouting({
  locales,
  defaultLocale: 'vi',
  localePrefix: 'as-needed',
  localeDetection: false,
  localeCookie: false,
  alternateLinks: false,
});

/** The address of a page in a language. */
export function localePath(locale: Locale, path = '/'): string {
  if (locale === routing.defaultLocale) return path;
  return `/${locale}${path === '/' ? '' : path}`;
}

/** The language of an address. */
export function localeOfPath(path: string): Locale {
  return locales.find((locale) => path === `/${locale}` || path.startsWith(`/${locale}/`)) ?? routing.defaultLocale;
}
