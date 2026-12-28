import { messageFor } from '@wallet-platform/platform-support';
import { getLocale, getTranslations } from 'next-intl/server';
import { loginPath } from '../../../auth/paths';
import { localePath } from '../../../i18n/routing';

const CODES = ['UNAUTHENTICATED', 'DEPENDENCY_TIMEOUT', 'UPSTREAM_UNAVAILABLE'];

interface Props {
  searchParams: Promise<{ code?: string | string[] }>;
}

export default async function SignInFailedPage({ searchParams }: Props) {
  const { code } = await searchParams;
  const locale = await getLocale();
  const t = await getTranslations('signInFailed');

  return (
    <>
      <h1>{t('title')}</h1>
      <p>{messageFor(CODES.find((known) => known === code) ?? 'UNAUTHENTICATED', locale)}</p>
      <p>
        <a className="button" href={loginPath(localePath(locale))}>
          {t('retry')}
        </a>
      </p>
    </>
  );
}
