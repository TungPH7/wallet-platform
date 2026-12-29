import { defineConfig } from 'eslint/config';
import repository from '../../eslint.config.mjs';

const notThisPackage = {
  name: '@playwright/test',
  message:
    'Use playwright/test: with this package Playwright gets into the image of wallet-web (docs/architecture/09-decisions/0035-e2e-runs-and-artifacts.md).',
};

export default defineConfig(
  repository,
  {
    files: ['**/*.{js,mjs,ts,tsx}'],
    rules: { 'no-restricted-imports': ['error', { paths: [notThisPackage] }] },
  },
  {
    // Replaces the options above for these files, so it repeats them.
    files: ['tests/**'],
    rules: {
      'no-restricted-imports': [
        'error',
        {
          paths: [
            notThisPackage,
            {
              name: 'playwright/test',
              allowTypeImports: true,
              message: 'Import test and expect from ../fixtures/test: it handles @observability and refuses traces.',
            },
          ],
        },
      ],
    },
  },
);
