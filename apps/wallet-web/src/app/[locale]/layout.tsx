import type { Metadata } from 'next';
import { hasLocale, NextIntlClientProvider } from 'next-intl';
import { getTranslations, setRequestLocale } from 'next-intl/server';
import { headers } from 'next/headers';
import { notFound } from 'next/navigation';
import type { ReactNode } from 'react';
import { logout } from '../../auth/logout';
import { loginPath } from '../../auth/paths';
import { getSession } from '../../auth/session';
import { localePath, routing } from '../../i18n/routing';
import { tenantOf } from '../../tenant/tenants';
import { LanguageSwitch } from '../../ui/language-switch';
import { PageLinks } from '../../ui/page-links';
import './globals.css';

interface Props {
  children: ReactNode;
  params: Promise<{ locale: string }>;
}

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations('frame');
  return { title: tenantOf(await headers())?.displayName ?? t('unknownTenant') };
}

/** The frame of every page: the brand of the tenant, the languages, login or logout, and the notice. */
export default async function LocaleLayout({ children, params }: Props) {
  const { locale } = await params;
  if (!hasLocale(routing.locales, locale)) notFound();
  setRequestLocale(locale);
  const t = await getTranslations('frame');
  const tenant = tenantOf(await headers());
  const session = await getSession();

  return (
    <html lang={locale}>
      <body>
        <p className="notice" role="note">
          {t('testEnvironment')}
        </p>
        <NextIntlClientProvider>
          <header>
            <a className="brand" href={localePath(locale)}>
              {tenant?.displayName ?? t('unknownTenant')}
            </a>
            <LanguageSwitch label={t('language')} />
            {tenant && !session && (
              // Not a Link: Next.js would load the address ahead of the click and so start a login.
              <a className="button" href={loginPath(localePath(locale))}>
                {t('signIn')}
              </a>
            )}
            {session && (
              <form action={logout}>
                <span>{session.displayName}</span>
                <button type="submit">{t('signOut')}</button>
              </form>
            )}
          </header>
          {session && <PageLinks />}
          <main>{children}</main>
        </NextIntlClientProvider>
      </body>
    </html>
  );
}
