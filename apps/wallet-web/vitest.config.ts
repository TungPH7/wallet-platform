import { createRequire } from 'node:module';
import { dirname, join } from 'node:path';
import { defineConfig } from 'vitest/config';

const serverOnly = dirname(createRequire(import.meta.url).resolve('server-only'));

export default defineConfig({
  resolve: {
    // The package throws unless the bundler of Next.js reads it for the server; this is what it gives there.
    alias: { 'server-only': join(serverOnly, 'empty.js') },
  },
  test: {
    // Named, because image/, which the slice builds, holds a copy of these files.
    include: ['src/**/*.test.ts', 'test/**/*.test.ts'],
    // One file measures time while another starts the application.
    fileParallelism: false,
    // next-intl imports modules of Next.js without their file extension, which only a bundler resolves
    // (https://next-intl.dev/docs/environments/testing).
    server: { deps: { inline: ['next-intl'] } },
    coverage: {
      provider: 'v8',
      // Every production source, so that a file without any test counts too.
      include: ['src/**/*.{ts,tsx}'],
      exclude: ['src/**/*.test.ts', 'src/**/*.d.ts'],
      reporter: ['text'],
    },
  },
});
