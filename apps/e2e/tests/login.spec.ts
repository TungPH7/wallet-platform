import { sampleUser } from '../fixtures/credentials';
import { settings } from '../fixtures/settings';
import { signIn } from '../fixtures/sign-in';
import { expect, test } from '../fixtures/test';

test('seededUserLogsInAndSeesDisplayName_IT02', async ({ page }) => {
  await signIn(page, settings.tenantId, 'an');

  // The page knows the name only when the browser has stored the Secure session cookie and sent it back.
  const { displayName } = sampleUser(settings.tenantId, 'an');
  await expect(page.getByRole('heading', { level: 1 })).toContainText(displayName);
  await expect(page.getByRole('note')).toContainText('môi trường thử nghiệm');
});
