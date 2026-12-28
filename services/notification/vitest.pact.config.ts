import { defineConfig } from 'vitest/config';

/** The contract tests, run by the script pact-generate. Each writes its contract into pacts/. */
export default defineConfig({
  test: {
    include: ['test/contract/**/*.spec.ts'],
    // Pact sends usage statistics when it loads a plugin, unless this is set.
    env: { PACT_DO_NOT_TRACK: 'true' },
  },
});
