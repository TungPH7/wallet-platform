import { readFileSync } from 'node:fs';
import { expect, test } from 'vitest';
import { parse } from 'yaml';
import { messageFor, preferredLocale, statusOf } from '../src/index.js';

interface CatalogFile {
  errors: { code: string; status: number; messages: { vi: string; en: string } }[];
}

const catalog = parse(
  readFileSync(new URL('../../../../contracts/errors/error-codes.yaml', import.meta.url), 'utf8'),
) as CatalogFile;

/** The codes and statuses that decision 0025, point 22, lists. */
const CODES: Record<number, string[]> = {
  400: [
    'INVALID_AMOUNT',
    'INVALID_CURRENCY',
    'UNSUPPORTED_CURRENCY',
    'INVALID_WALLET_NUMBER',
    'INVALID_NOTE',
    'MALFORMED_BODY',
    'INVALID_LIMIT',
    'IDEMPOTENCY_KEY_REQUIRED',
    'IDEMPOTENCY_KEY_INVALID',
  ],
  401: ['UNAUTHENTICATED'],
  403: ['TENANT_MISMATCH', 'ORIGIN_NOT_ALLOWED'],
  404: ['NOT_FOUND', 'WALLET_NOT_FOUND', 'UNKNOWN_TENANT_HOST'],
  405: ['METHOD_NOT_ALLOWED'],
  413: ['PAYLOAD_TOO_LARGE'],
  415: ['UNSUPPORTED_MEDIA_TYPE'],
  422: ['INSUFFICIENT_FUNDS', 'SAME_WALLET', 'IDEMPOTENCY_KEY_REUSED', 'BALANCE_LIMIT_EXCEEDED'],
  500: ['INTERNAL_ERROR'],
  503: ['UPSTREAM_UNAVAILABLE', 'DEPENDENCY_TIMEOUT'],
  504: ['UPSTREAM_TIMEOUT'],
};

test('catalogHasEveryCodeWithBothLanguages_IT06', () => {
  for (const [status, codes] of Object.entries(CODES)) {
    for (const code of codes) {
      expect(statusOf(code), code).toBe(Number(status));
      expect(messageFor(code, 'vi'), code).toMatch(/\S/);
      expect(messageFor(code, 'en'), code).toMatch(/\S/);
      expect(messageFor(code, 'en'), code).not.toBe(messageFor(code, 'vi'));
    }
  }

  const insufficientFunds = catalog.errors.find(({ code }) => code === 'INSUFFICIENT_FUNDS');
  expect(messageFor('INSUFFICIENT_FUNDS', 'vi')).toBe(insufficientFunds?.messages.vi);
});

test('everyEntryOfTheFileIsServedAsItIs', () => {
  expect(catalog.errors.map(({ code }) => code).sort()).toEqual(Object.values(CODES).flat().sort());
  for (const { code, status, messages } of catalog.errors) {
    expect(statusOf(code)).toBe(status);
    expect(messageFor(code, 'vi')).toBe(messages.vi);
    expect(messageFor(code, 'en')).toBe(messages.en);
  }
});

test.each(['NO_SUCH_CODE', '', 'constructor', '__proto__'])('unknownCodeIsRefused: %j', (code) => {
  expect(() => statusOf(code)).toThrow(`no code "${code}"`);
  expect(() => messageFor(code, 'vi')).toThrow(`no code "${code}"`);
});

// The same cases as ErrorCatalogTest of the Java library. preferredLocale names the headers that still differ.
test.each([
  ['en', 'en'],
  ['EN', 'en'],
  ['en-US', 'en'],
  ['en-US,en;q=0.9,vi;q=0.8', 'en'],
  ['vi;q=0.8,en;q=0.9', 'en'],
  ['fr,en;q=0.5', 'en'],
  ['vi', 'vi'],
  ['vi-VN,vi;q=0.9,en;q=0.8', 'vi'],
  ['en;q=0.3,vi;q=0.7', 'vi'],
  ['fr', 'vi'],
  ['*', 'vi'],
  ['en;q=0', 'vi'],
  ['en;q=0,vi', 'vi'],
  ['en,', 'en'],
  [' en , ,', 'en'],
  ['en;q=0.1234', 'en'],
  ['vi;q=0.1234,en;q=0.1235', 'en'],
  ['en;q=1.0000', 'en'],
  ['en;q=.5', 'en'],
  ['en;q =0.5', 'en'],
  ['en-*', 'en'],
])('acceptLanguageChoosesTheLanguage_IT06: %s', (header, locale) => {
  expect(preferredLocale(header)).toBe(locale);
});

test.each([
  ...[undefined, '', ' ', ',', 'en;q=high', 'en;q=7', 'e_n', '@#!', ';;;', 'en;q=0.5;q'],
  ...[',en', 'en,,vi;q=0.1', 'en;q=1.0001', 'en;q=', 'en;q=.', 'en\t;q=0.5', 'en-'],
])('missingOrMalformedAcceptLanguageGivesVietnamese_IT06: %j', (header) => {
  expect(preferredLocale(header)).toBe('vi');
});
