import { defineConfig } from 'vitest/config';

export default defineConfig({
  test: {
    // Named, because image/, which the slice builds, holds a copy of these files.
    include: ['src/**/*.spec.ts', 'test/**/*.spec.ts'],
    coverage: {
      provider: 'v8',
      // Every production source, so that a file without any test counts too.
      include: ['src/**/*.ts'],
      exclude: ['src/**/*.spec.ts'],
      reporter: ['text'],
    },
  },
});
