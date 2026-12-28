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

// One language range with an optional weight, without spaces (RFC 9110, sections 12.4.2 and 12.5.4). Like
// Locale.LanguageRange.parse of Java it takes more than the RFC allows: any number of digits, for example.
const LANGUAGE_RANGE = /^(\*|[a-z]{1,8}(?:-(?:[a-z0-9]{1,8}|\*))*)(?:;q=(\d+(?:\.\d*)?|\.\d+))?$/i;

/**
 * Chooses the language of an answer from an Accept-Language header. Vietnamese is the default: for no header, for
 * one that asks for neither language, and for one that is malformed.
 *
 * It is meant to choose as ErrorCatalog of the Java library does. Three rare kinds of header are known to differ:
 * - a weight in another notation of Java, such as `5e-1`, `0.5f` or `+0.5`: malformed here, a number there;
 * - the name of the header repeated in its value, `Accept-Language: en`: malformed here, skipped there;
 * - a header that refuses a language and also asks for it, `en;q=0,en`: English here, Vietnamese there.
 */
export function preferredLocale(acceptLanguage: string | undefined): Locale {
  const parts = (acceptLanguage ?? '').replaceAll(' ', '').split(',');
  while (parts.at(-1) === '') parts.pop();

  let best: Locale = 'vi';
  let bestWeight = 0;
  for (const part of parts) {
    const match = LANGUAGE_RANGE.exec(part);
    const weight = Number(match?.[2] ?? 1);
    if (!match || weight > 1) {
      return 'vi';
    }
    const language = match[1]!.split('-')[0]!.toLowerCase();
    if ((language === 'vi' || language === 'en') && weight > bestWeight) {
      best = language;
      bestWeight = weight;
    }
  }
  return best;
}
