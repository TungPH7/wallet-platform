import { hasLocale } from 'next-intl';
import { getTranslations, setRequestLocale } from 'next-intl/server';
import { getSession } from '../../auth/session';
import { routing } from '../../i18n/routing';

interface Props {
  params: Promise<{ locale: string }>;
  searchParams: Promise<{ signOut?: string | string[] }>;
}

export default async function HomePage({ params, searchParams }: Props) {
  const { locale } = await params;
  const { signOut } = await searchParams; // set by logout()
  if (hasLocale(routing.locales, locale)) setRequestLocale(locale);
  const t = await getTranslations('home');
  const session = await getSession();

  return (
    <>
      <h1>{session ? t('signedIn', { name: session.displayName }) : t('signedOut')}</h1>
      {!session && signOut === 'incomplete' && <p role="status">{t('signOutIncomplete')}</p>}
      <p>{session ? t('signedInHint') : t('signedOutHint')}</p>
    </>
  );
}
