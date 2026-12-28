import { messageFor } from '@wallet-platform/platform-support';
import { getLocale, getTranslations } from 'next-intl/server';
import { headers } from 'next/headers';
import { localePath } from '../../i18n/routing';
import { tenantOf } from '../../tenant/tenants';

export default async function NotFoundPage() {
  const locale = await getLocale();
  const t = await getTranslations('notFound');
  const tenant = tenantOf(await headers());

  return (
    <>
      <h1>{messageFor(tenant ? 'NOT_FOUND' : 'UNKNOWN_TENANT_HOST', locale)}</h1>
      {tenant && (
        <p>
          <a href={localePath(locale)}>{t('home')}</a>
        </p>
      )}
    </>
  );
}
