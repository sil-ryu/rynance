import { formatTry } from "../money";
import { DISCRETIONARY, type Category, type Tx } from "./types";

const ISTANBUL_OFFSET_MS = 3 * 3_600_000;
const HOUR_MS = 3_600_000;

/** Recurring obligations: counted as-is in forecasts rather than extrapolated. */
const FIXED: ReadonlySet<Category> = new Set<Category>(["RENT", "BILLS", "SUBSCRIPTIONS"]);
/** Recurring passes in other categories, e.g. a monthly metrobus "abonman". */
const FIXED_PATTERN = /ABONMAN|ABONELIK/i;
const isFixed = (t: Tx) => FIXED.has(t.category) || FIXED_PATTERN.test(t.description);

const categoryLabel = (c: Category) => c.charAt(0) + c.slice(1).toLowerCase().replace(/_/g, " ");

export interface Signal {
  key: string;
  label: string;
  detail: string;
  weight: number;
}

export interface MonthInsights {
  month: string;
  spentMinor: number;
  byCategory: { category: Category; spentMinor: number; pct: number; count: number }[];
  impulse: { score: number; signals: Signal[] };
  forecast: { projectedSpendMinor: number; allowanceBudgetMinor: number; onTrack: boolean };
  recommendations: string[];
  impulseTxIds: Set<string>;
}

/** Istanbul-local hour/day helpers (Turkey is fixed UTC+3). */
function local(iso: string) {
  const d = new Date(Date.parse(iso) + ISTANBUL_OFFSET_MS);
  return { hour: d.getUTCHours(), day: d.toISOString().slice(0, 10), month: d.toISOString().slice(0, 7) };
}

export function monthOf(date: Date): string {
  return new Date(date.getTime() + ISTANBUL_OFFSET_MS).toISOString().slice(0, 7);
}

function median(xs: number[]): number {
  if (!xs.length) return 0;
  const s = [...xs].sort((a, b) => a - b);
  const mid = s.length >> 1;
  return s.length % 2 ? s[mid] : (s[mid - 1] + s[mid]) / 2;
}

/**
 * Heuristic spending-pattern analysis. This is the v1 "model": transparent rules whose
 * signals double as features for the learned model planned in docs/ROADMAP.md.
 *
 * @param txs transactions covering at least `month` (older ones are used for baselines)
 */
export function analyzeMonth(
  txs: Tx[],
  month: string,
  allowanceBudgetMinor: number,
  now: Date = new Date(),
): MonthInsights {
  const inMonth = txs.filter((t) => local(t.bookedAt).month === month);
  const spending = inMonth.filter((t) => t.amountMinor < 0 && t.category !== "TRANSFER");
  const spend = (t: Tx) => -t.amountMinor;
  const spentMinor = spending.reduce((a, t) => a + spend(t), 0);

  // Category breakdown
  const cats = new Map<Category, { spentMinor: number; count: number }>();
  for (const t of spending) {
    const c = cats.get(t.category) ?? { spentMinor: 0, count: 0 };
    c.spentMinor += spend(t);
    c.count += 1;
    cats.set(t.category, c);
  }
  const byCategory = [...cats.entries()]
    .map(([category, v]) => ({
      category,
      ...v,
      pct: spentMinor ? Math.round((v.spentMinor / spentMinor) * 1000) / 10 : 0,
    }))
    .sort((a, b) => b.spentMinor - a.spentMinor);

  const discretionary = spending.filter((t) => DISCRETIONARY.has(t.category));
  const impulseTxIds = new Set<string>();
  const signals: Signal[] = [];

  // 1. Late-night purchases (22:00–04:59 local)
  const lateNight = discretionary.filter((t) => {
    const h = local(t.bookedAt).hour;
    return h >= 22 || h < 5;
  });
  if (lateNight.length) {
    lateNight.forEach((t) => impulseTxIds.add(t.id));
    signals.push({
      key: "late_night",
      label: "Late-night purchases",
      detail: `${lateNight.length} discretionary purchase(s) between 22:00 and 05:00`,
      weight: Math.min(25, lateNight.length * 5),
    });
  }

  // 2. Payday splurge: discretionary spend within 48h after an income lands
  const incomes = inMonth.filter((t) => t.amountMinor > 0 && t.category === "INCOME");
  const afterPayday = discretionary.filter((t) =>
    incomes.some((i) => {
      const dt = Date.parse(t.bookedAt) - Date.parse(i.bookedAt);
      return dt >= 0 && dt <= 48 * HOUR_MS;
    }),
  );
  const afterPaydayMinor = afterPayday.reduce((a, t) => a + spend(t), 0);
  if (allowanceBudgetMinor > 0 && afterPaydayMinor > allowanceBudgetMinor * 0.25) {
    afterPayday.forEach((t) => impulseTxIds.add(t.id));
    signals.push({
      key: "payday_splurge",
      label: "Payday splurge",
      detail: `${formatTry(afterPaydayMinor)} spent on wants within 48h of payday`,
      weight: 20,
    });
  }

  // 3. Many small discretionary purchases ("death by a thousand cuts")
  const small = discretionary.filter((t) => spend(t) < 30_000);
  if (small.length > 12) {
    signals.push({
      key: "small_frequent",
      label: "Frequent small buys",
      detail: `${small.length} purchases under ${formatTry(30_000)} this month`,
      weight: Math.min(20, 8 + (small.length - 12) * 2),
    });
  }

  // 4. Spike days: discretionary day total > 3× the median day (and > ₺500)
  const perDay = new Map<string, number>();
  for (const t of discretionary) perDay.set(local(t.bookedAt).day, (perDay.get(local(t.bookedAt).day) ?? 0) + spend(t));
  const med = median([...perDay.values()]);
  const spikeDays = [...perDay.entries()].filter(([, v]) => v > Math.max(50_000, med * 3)).map(([d]) => d);
  if (spikeDays.length) {
    discretionary.filter((t) => spikeDays.includes(local(t.bookedAt).day)).forEach((t) => impulseTxIds.add(t.id));
    signals.push({
      key: "spike_days",
      label: "Spending spikes",
      detail: `${spikeDays.length} day(s) with wants spending over 3× your typical day`,
      weight: Math.min(20, spikeDays.length * 7),
    });
  }

  // 5. Food delivery share
  const delivery = cats.get("FOOD_DELIVERY")?.spentMinor ?? 0;
  const deliveryPct = spentMinor ? (delivery / spentMinor) * 100 : 0;
  if (deliveryPct > 15) {
    signals.push({
      key: "delivery_share",
      label: "Delivery habit",
      detail: `Food delivery is ${deliveryPct.toFixed(0)}% of your spending`,
      weight: 15,
    });
  }

  const score = Math.min(100, signals.reduce((a, s) => a + s.weight, 0));

  // Forecast: fixed costs count once; only variable spending is extrapolated at the current pace.
  const [y, m] = month.split("-").map(Number);
  const daysInMonth = new Date(Date.UTC(y, m, 0)).getUTCDate();
  const isCurrent = monthOf(now) === month;
  const elapsed = isCurrent ? Math.max(1, Number(local(now.toISOString()).day.slice(8, 10))) : daysInMonth;
  const fixedMinor = spending.filter(isFixed).reduce((a, t) => a + spend(t), 0);
  const variableMinor = spentMinor - fixedMinor;
  const projectedSpendMinor = fixedMinor + Math.round((variableMinor / elapsed) * daysInMonth);
  const onTrack = allowanceBudgetMinor === 0 || projectedSpendMinor <= allowanceBudgetMinor;

  const recommendations = recommend({ signals, byCategory, projectedSpendMinor, allowanceBudgetMinor, onTrack, delivery });

  return {
    month,
    spentMinor,
    byCategory,
    impulse: { score, signals: signals.sort((a, b) => b.weight - a.weight) },
    forecast: { projectedSpendMinor, allowanceBudgetMinor, onTrack },
    recommendations,
    impulseTxIds,
  };
}

function recommend(x: {
  signals: Signal[];
  byCategory: MonthInsights["byCategory"];
  projectedSpendMinor: number;
  allowanceBudgetMinor: number;
  onTrack: boolean;
  delivery: number;
}): string[] {
  const out: string[] = [];
  const has = (k: string) => x.signals.some((s) => s.key === k);
  if (!x.onTrack) {
    out.push(
      `At this pace you'll spend ${formatTry(x.projectedSpendMinor)} against a ${formatTry(x.allowanceBudgetMinor)} allowance. Follow the daily safe-spend number until payday.`,
    );
  }
  if (has("late_night")) out.push("Most impulse buys happen late. Delete saved cards from shopping apps or set a 22:00 phone curfew for them.");
  if (has("payday_splurge")) out.push("Payday is your weak spot. Wait 48 hours after salary lands before buying any want.");
  if (has("small_frequent")) out.push("Small buys add up. Batch wants into one weekly purchase, or add them to a list and revisit after 3 days.");
  if (has("delivery_share")) {
    out.push(`Cooking two more nights a week would cut delivery by about ${formatTry(Math.round(x.delivery * 0.3))} a month.`);
  }
  const top = x.byCategory.find((c) => c.category !== "RENT" && c.category !== "BILLS");
  if (top && top.pct > 30) out.push(`${categoryLabel(top.category)} is ${top.pct}% of spending — set a soft cap for it.`);
  if (!out.length) out.push("Calm month. Your locks are doing their job — keep the streak going.");
  return out;
}
