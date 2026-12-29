import { createFormatter, createTranslator } from 'next-intl';
import type { Locale } from '@wallet-platform/platform-support';
import en from '../src/i18n/messages/en.json';
import vi from '../src/i18n/messages/vi.json';

// Stands in for next/headers and next-intl/server, which only work while Next.js answers a request. A test names it
// in vi.mock() and describes the request here.

export const messages = { vi, en };

interface Cookie {
  value: string;
  options: { maxAge?: number };
}

export const request = {
  host: '',
  origin: undefined as string | undefined,
  locale: 'vi' as Locale,
  cookies: new Map<string, Cookie>(),
};

export const headers = async (): Promise<Headers> => {
  const all = new Headers({ host: request.host });
  if (request.origin !== undefined) all.set('origin', request.origin);
  return all;
};

export const cookies = async () => ({
  get: (name: string) => {
    const cookie = request.cookies.get(name);
    return cookie && { name, value: cookie.value };
  },
  set: (name: string, value: string, options: Cookie['options']) => {
    if (options.maxAge === 0) request.cookies.delete(name);
    else request.cookies.set(name, { value, options });
  },
});

export const getLocale = async (): Promise<Locale> => request.locale;
export const getFormatter = async () => createFormatter({ locale: request.locale, timeZone: 'Asia/Ho_Chi_Minh' });
export const setRequestLocale = (locale: Locale): void => void (request.locale = locale);
export const getRequestConfig = <T>(create: T): T => create;
export const getTranslations = async (namespace: keyof typeof vi) =>
  createTranslator({ locale: request.locale, messages: messages[request.locale], namespace });
