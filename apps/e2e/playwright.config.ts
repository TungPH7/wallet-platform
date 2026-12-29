import { defineConfig } from 'playwright/test';
import { settings } from './fixtures/settings';

// Why each of these values: docs/architecture/09-decisions/0035-e2e-runs-and-artifacts.md
export default defineConfig({
  testDir: 'tests',
  // Every file that Playwright writes is under .playwright/, which git ignores.
  outputDir: '.playwright/results',
  reporter: [['list'], ['html', { outputFolder: '.playwright/report', open: 'never' }]],

  // The scenarios share one slice: its balances, and later its containers, which some of them stop.
  workers: 1,
  // A scenario that passes only at the second attempt has found something. It must not look like a pass.
  retries: 0,
  forbidOnly: !!process.env.CI,

  // On CI the default is true, and the report would carry the name and e-mail address of the commit's author.
  captureGitInfo: { commit: false, diff: false },

  use: {
    browserName: 'chromium',
    baseURL: settings.webOrigin,
    // A trace holds the body of the login request, so the password, and the session cookie. fixtures/test.ts
    // refuses to run with one, also when it is asked for on the command line.
    trace: 'off',
    video: 'off',
    screenshot: 'only-on-failure',
  },
});
