import { expect, type Locator, type Page } from 'playwright/test';
import { passwordOf } from './credentials';

/**
 * Signs in from the home page, through the login page of the tenant's realm. Returns when the application shows
 * the user as signed in, so the scenario can open any page next.
 */
export async function signIn(page: Page, tenantId: string, username: string): Promise<void> {
  await page.goto('/');
  await page.getByRole('link', { name: 'Đăng nhập' }).click();
  // By field name: the labels follow the language of the login page.
  await page.locator('input[name="username"]').fill(username);
  await sendPassword(page.locator('input[name="password"]'), passwordOf(tenantId, username));
  // Only a signed-in page of the application has this button; the login page and /sign-in-failed do not.
  await expect(
    page.getByRole('button', { name: 'Đăng xuất' }),
    `${username} of ${tenantId} must be signed in after the login form was sent`,
  ).toBeVisible();
}

/**
 * Fills the field, sends its form and empties the field again, in one step.
 *
 * `fill` would put the password into the title of a step in the report, and a scenario that fails while the field
 * is filled would save it there in the page snapshot. Here it is in the page only during this call:
 * `requestSubmit` copies the fields before it returns, so emptying the field changes nothing that is sent.
 */
async function sendPassword(field: Locator, password: string): Promise<void> {
  await field.evaluate((input: HTMLInputElement, value) => {
    const { form } = input;
    if (!form) throw new Error('the password field is in no form');
    input.value = value;
    form.requestSubmit();
    input.value = '';
  }, password);
}
