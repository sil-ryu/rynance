import type { BankProvider, BankTransaction, LinkedAccount, SyncContext } from "./types";

const DAY_MS = 86_400_000;
const HISTORY_DAYS = 90;

/** Mulberry32 — tiny deterministic PRNG so the same account always yields the same history. */
function rng(seed: number) {
  return () => {
    seed |= 0;
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function hash(s: string): number {
  let h = 2166136261;
  for (let i = 0; i < s.length; i++) h = Math.imul(h ^ s.charCodeAt(i), 16777619);
  return h >>> 0;
}

/**
 * Profile: no rent or food costs, so the whole allowance is discretionary except the metrobus pass.
 * [description, min TRY, max TRY, relative frequency, late-night prone]
 */
const MERCHANTS: [string, number, number, number, boolean][] = [
  ["GETIR ISTANBUL", 60, 300, 3, true],
  ["YEMEKSEPETI*BURGER", 180, 450, 4, true],
  ["TRENDYOL YEMEK", 150, 380, 3, true],
  ["TRENDYOL.COM ISTANBUL", 150, 1500, 2, true],
  ["HEPSIBURADA.COM", 150, 1800, 1, true],
  ["STARBUCKS MODA", 95, 220, 5, false],
  ["SIMIT SARAYI", 30, 90, 3, false],
  ["STEAM PURCHASE", 120, 900, 1, true],
  ["BITAKSI", 120, 450, 2, true],
  ["CINEMAXIMUM KANYON", 180, 400, 1, false],
  ["UDEMY ONLINE", 300, 700, 0.3, false],
];
const TOTAL_FREQ = MERCHANTS.reduce((a, m) => a + m[3], 0);

/** Fixed monthly costs: [day of month, description, TRY]. Pass price is approximate. */
const MONTHLY: [number, string, number][] = [
  [2, "ISTANBULKART ABONMAN METROBUS", 1500],
  [12, "NETFLIX.COM", 230],
  [12, "SPOTIFY P1", 100],
];

function pickMerchant(r: () => number) {
  let x = r() * TOTAL_FREQ;
  for (const m of MERCHANTS) {
    x -= m[3];
    if (x <= 0) return m;
  }
  return MERCHANTS[0];
}

/** Istanbul local date/time → UTC ISO string. */
function istanbul(y: number, mo: number, d: number, h: number, mi: number): string {
  return new Date(Date.UTC(y, mo, d, h - 3, mi)).toISOString();
}

/**
 * Simulated Kuveyt Türk-like account: 90 days of salary, bills and realistic impulse-prone
 * spending. Deterministic per account, so repeated syncs are idempotent.
 */
export const mockBank: BankProvider = {
  id: "mock",
  async fetchTransactions(account: LinkedAccount, ctx: SyncContext): Promise<BankTransaction[]> {
    const out: BankTransaction[] = [];
    // Start on a payday so the history never spends money that hasn't arrived yet.
    const back = new Date(ctx.now.getTime() - HISTORY_DAYS * DAY_MS + 3 * 3_600_000);
    const start = Date.UTC(back.getUTCFullYear(), back.getUTCMonth(), ctx.paydayDay) - 3 * 3_600_000;
    for (let t = start; t <= ctx.now.getTime(); t += DAY_MS) {
      const day = new Date(t + 3 * 3_600_000); // Istanbul calendar day
      const y = day.getUTCFullYear();
      const mo = day.getUTCMonth();
      const d = day.getUTCDate();
      const key = `${y}-${mo + 1}-${d}`;
      const r = rng(hash(`${account.id}:${key}`));

      if (d === ctx.paydayDay) {
        out.push({
          externalId: `${key}:salary`,
          bookedAt: istanbul(y, mo, d, 9, 15),
          amountMinor: ctx.monthlyIncomeMinor,
          description: "MAAS ODEMESI AR-GE",
        });
      }
      for (const [md, desc, tryAmount] of MONTHLY) {
        if (d === md) {
          out.push({ externalId: `${key}:${desc}`, bookedAt: istanbul(y, mo, d, 10, 0), amountMinor: -tryAmount * 100, description: desc });
        }
      }

      // Spending: busier right after payday and on weekends.
      const daysSincePayday = (d - ctx.paydayDay + 31) % 31;
      const weekend = day.getUTCDay() === 0 || day.getUTCDay() === 6;
      const n = Math.floor(r() * 1.3 + (daysSincePayday < 3 ? 1.5 : 0) + (weekend ? 0.5 : 0));
      for (let i = 0; i < n; i++) {
        const [desc, min, max, , lateProne] = pickMerchant(r);
        const late = lateProne && r() < 0.35;
        const hour = late ? 22 + Math.floor(r() * 4) : 9 + Math.floor(r() * 12);
        const amount = Math.round((min + r() * (max - min)) * 100);
        out.push({
          externalId: `${key}:${i}`,
          bookedAt: istanbul(y, mo, d, hour % 24, Math.floor(r() * 60)),
          amountMinor: -amount,
          description: desc,
        });
      }
    }
    const since = ctx.since?.getTime() ?? 0;
    return out.filter((t) => Date.parse(t.bookedAt) > since && Date.parse(t.bookedAt) <= ctx.now.getTime());
  },
};
