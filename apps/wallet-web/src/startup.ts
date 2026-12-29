import { readConfig } from './config';

/** Ends the process when a variable is missing or wrong, so that a bad deployment never becomes ready. */
export function stopOnInvalidConfig(): void {
  try {
    readConfig();
  } catch (error) {
    console.error(error instanceof Error ? error.message : error);
    process.exit(1);
  }
}
