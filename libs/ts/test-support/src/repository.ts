import { fileURLToPath } from 'node:url';

/** Absolute path of a file or directory given relative to the root of the repository. */
export const repositoryPath = (path: string): string => fileURLToPath(new URL(`../../../../${path}`, import.meta.url));
