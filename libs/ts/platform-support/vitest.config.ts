import { defineConfig } from 'vitest/config';

export default defineConfig({
  test: {
    include: ['test/**/*.test.ts'],
    coverage: {
      provider: 'v8',
      // Every production source, so that a file without any test counts too.
      include: ['src/**/*.ts'],
      reporter: ['text'],
    },
  },
});
