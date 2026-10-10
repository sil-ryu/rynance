/** Calendar helpers in Istanbul time (fixed UTC+3, no DST since 2016). */

const OFFSET_MS = 3 * 3_600_000;
const DAY_MS = 86_400_000;

export function istanbulParts(now: Date) {
  const d = new Date(now.getTime() + OFFSET_MS);
  return { y: d.getUTCFullYear(), m: d.getUTCMonth() + 1, d: d.getUTCDate() };
}

/** [start, end) of an Istanbul calendar month ("YYYY-MM") as UTC ISO strings. */
export function monthRange(month: string): [string, string] {
  const [y, m] = month.split("-").map(Number);
  const start = new Date(Date.UTC(y, m - 1, 1) - OFFSET_MS).toISOString();
  const end = new Date(Date.UTC(y, m, 1) - OFFSET_MS).toISOString();
  return [start, end];
}

export function daysInMonth(y: number, m: number): number {
  return new Date(Date.UTC(y, m, 0)).getUTCDate();
}

/** Whole days from today (Istanbul) until the next payday; 0 never happens — payday itself counts a full cycle. */
export function daysUntilPayday(now: Date, paydayDay: number): number {
  const { y, m, d } = istanbulParts(now);
  const today = Date.UTC(y, m - 1, d);
  const next = d < paydayDay ? Date.UTC(y, m - 1, paydayDay) : Date.UTC(y, m, paydayDay);
  return Math.round((next - today) / DAY_MS);
}

export const isMonth = (s: string) => /^\d{4}-(0[1-9]|1[0-2])$/.test(s);
