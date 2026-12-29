import 'server-only';
import { type Locale, messageFor } from '@wallet-platform/platform-support';
import { type ApiInit, apiFetch } from '../gateway/api-fetch';

export interface ApiSuccess<T> {
  ok: true;
  status: number;
  data: T;
}

export interface ApiFailure {
  ok: false;
  status: number;
  /** Missing when the answer did not come from the API, such as the empty 400 of a web server in front of it. */
  code: string | undefined;
}

/** Calls the API with apiFetch, which can throw a redirect, and reads the answer without trusting its form. */
export async function callApi<T>(
  path: string,
  isExpected: (body: unknown) => body is T,
  init?: ApiInit,
): Promise<ApiSuccess<T> | ApiFailure> {
  const answer = await apiFetch(path, init);
  const { status } = answer;
  const body = parsed(await answer.text());
  if (answer.ok && isExpected(body)) return { ok: true, status, data: body };
  const code = (body as { code?: unknown } | null | undefined)?.code;
  return { ok: false, status, code: typeof code === 'string' ? code : undefined };
}

function parsed(text: string): unknown {
  try {
    return JSON.parse(text);
  } catch {
    return undefined;
  }
}

/** The text of the catalog for a code. One that is missing or not known here becomes the general message. */
export function errorText(code: string | undefined, locale: Locale): string {
  try {
    return messageFor(code ?? '', locale);
  } catch {
    return messageFor('INTERNAL_ERROR', locale);
  }
}
