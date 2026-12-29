import type { Locale } from '@wallet-platform/platform-support';
import { getTranslations } from 'next-intl/server';
import { type ApiFailure, errorText } from '../api/call-api';
import { loginPath } from '../auth/paths';
import { localePath } from '../i18n/routing';

/** What a page shows in place of data that the API did not give. `path` is the page, without its language. */
export async function failureNotice({ code }: ApiFailure, locale: Locale, path: string) {
  const t = await getTranslations('failure');
  const page = localePath(locale, path);
  return (
    <>
      <p role="alert">{errorText(code, locale)}</p>
      <p>
        {code === 'UNAUTHENTICATED' ? (
          <a className="button" href={loginPath(page)}>
            {t('signIn')}
          </a>
        ) : (
          <a className="button" href={page}>
            {t('retry')}
          </a>
        )}
      </p>
    </>
  );
}
