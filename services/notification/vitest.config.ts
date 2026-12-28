import { defineConfig } from 'vitest/config';

export default defineConfig({
  test: {
    // Named, because image/, which the slice builds, holds a copy of these files.
    include: ['src/**/*.spec.ts', 'test/**/*.spec.ts'],
    // They need a plugin that Pact downloads; the script pact-generate runs them.
    exclude: ['test/contract/**'],
    // Two files start containers and measure time: one after the other they need half the memory and disturb no clock.
    fileParallelism: false,
    coverage: {
      provider: 'v8',
      // Every production source, so that a file without any test counts too.
      include: ['src/**/*.ts'],
      exclude: ['src/**/*.spec.ts'],
      reporter: ['text'],
    },
  },
});
