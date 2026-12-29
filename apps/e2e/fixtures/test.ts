import { test as base } from 'playwright/test';
import { settings } from './settings';

export { expect } from 'playwright/test';

const OBSERVABILITY_TAG = '@observability';

/** The `test` of every scenario. Import it from here and not from playwright/test: it carries the rules below. */
export const test = base.extend<{ rules: void }>({
  rules: [
    async ({ trace }, use, testInfo) => {
      if (trace !== 'off') {
        throw new Error('Tracing is not allowed here: a trace holds the password and the session cookie (README.md)');
      }
      testInfo.skip(
        settings.observability === 'off' && testInfo.tags.includes(OBSERVABILITY_TAG),
        'observability is off in this run (E2E_OBSERVABILITY=off)',
      );
      await use();
    },
    // Automatic fixtures are set up before the others, so a skipped scenario opens no browser page.
    { auto: true },
  ],
});
