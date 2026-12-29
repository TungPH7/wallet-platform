import type { getFormatter } from 'next-intl/server';

type Formatter = Awaited<ReturnType<typeof getFormatter>>;

/** Whole units: the only currency of the platform, VND, has no smaller one. A bigint cannot be rounded on the way. */
export function formatMoney(format: Formatter, amount: number, currency: string): string {
  return format.number(BigInt(amount), { style: 'currency', currency });
}

export function formatTime(format: Formatter, time: string): string {
  return format.dateTime(new Date(time), { dateStyle: 'medium', timeStyle: 'short' });
}
