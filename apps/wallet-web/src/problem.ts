import { type Locale, messageFor, statusOf } from '@wallet-platform/platform-support';

/** An error answer in the common form of the platform (RFC 9457 with a `code`), with the text of the catalog. */
export function problemResponse(code: string, locale: Locale): Response {
  const status = statusOf(code);
  const message = messageFor(code, locale);
  return Response.json(
    { type: 'about:blank', title: message, status, detail: message, code },
    { status, headers: { 'Content-Type': 'application/problem+json', 'Cache-Control': 'no-store' } },
  );
}
