import { readFileSync } from 'node:fs';
import { parse } from 'yaml';

/** The languages of the error texts. */
export type Locale = 'vi' | 'en';

interface ErrorEntry {
  code: string;
  status: number;
  messages: Record<Locale, string>;
}

// The build copies contracts/errors/error-codes.yaml into dist. The path is the same seen from src and from
// dist, so tests that run the sources read the file of the build too.
const CATALOG = new URL('../dist/error-codes.yaml', import.meta.url);

const entries = new Map(
  (parse(readFileSync(CATALOG, 'utf8')) as { errors: ErrorEntry[] }).errors.map((entry) => [entry.code, entry]),
);

function entry(code: string): ErrorEntry {
  const found = entries.get(code);
  if (!found) {
    throw new Error(`The error catalog has no code "${code}"`);
  }
  return found;
}

/** The HTTP status of an error code. An unknown code is a fault of the caller and throws. */
export function statusOf(code: string): number {
  return entry(code).status;
}

/** The text of an error code for the user. An unknown code is a fault of the caller and throws. */
export function messageFor(code: string, locale: Locale): string {
  return entry(code).messages[locale];
}

// One language range with an optional weight from 0 to 1 (RFC 9110, sections 12.4.2 and 12.5.4).
const LANGUAGE_RANGE = /^(\*|[a-z]{1,8}(?:-[a-z0-9]{1,8})*)(?:\s*;\s*q=(0(?:\.\d{0,3})?|1(?:\.0{0,3})?))?$/i;

/**
 * Chooses the language of an answer from an Accept-Language header. Vietnamese is the default: for no header,
 * for one that asks for neither language, and for one that is malformed.
 */
export function preferredLocale(acceptLanguage: string | undefined): Locale {
  let best: Locale = 'vi';
  let bestWeight = 0;
  for (const part of (acceptLanguage ?? '').split(',')) {
    const match = LANGUAGE_RANGE.exec(part.trim());
    if (!match) {
      return 'vi';
    }
    const language = match[1]!.split('-')[0]!.toLowerCase();
    const weight = Number(match[2] ?? 1);
    if ((language === 'vi' || language === 'en') && weight > bestWeight) {
      best = language;
      bestWeight = weight;
    }
  }
  return best;
}
