import { MICRO } from "../money";
import type { Sleeve } from "./types";

export interface Asset {
  symbol: string;
  name: string;
  sleeve: Sleeve;
  targetWeight: number; // percent of the sleeve
}

/**
 * Model portfolios. SHORT = liquid, low-volatility (the "quick money" side: gains get harvested
 * to the allowance). LONG = growth, bought monthly (dollar-cost averaging) and held.
 * Symbols are placeholders the broker adapter maps to real instruments.
 */
export const UNIVERSE: Asset[] = [
  { symbol: "MONEY-MKT", name: "Money market participation fund", sleeve: "SHORT", targetWeight: 70 },
  { symbol: "SUKUK-S", name: "Short-term sukuk fund", sleeve: "SHORT", targetWeight: 30 },
  { symbol: "GLOBAL-EQ", name: "Global equity index fund", sleeve: "LONG", targetWeight: 50 },
  { symbol: "TR-EQ", name: "BIST 100 index fund", sleeve: "LONG", targetWeight: 25 },
  { symbol: "GOLD", name: "Gold participation fund", sleeve: "LONG", targetWeight: 25 },
];

export const assetsFor = (sleeve: Sleeve) => UNIVERSE.filter((a) => a.sleeve === sleeve);

export interface Holding {
  symbol: string;
  quantityMicro: number;
}

export interface PlannedTrade {
  symbol: string;
  side: "BUY" | "SELL";
  quantityMicro: number;
  priceMinor: number;
  amountMinor: number;
}

/** Overweight positions are only trimmed when they drift this many percentage points. */
export const DRIFT_THRESHOLD_PCT = 5;

/**
 * Plan trades that move a sleeve toward its target weights: trim positions that drifted
 * above target, then spend all available cash buying the most underweight assets.
 */
export function planRebalance(
  sleeve: Sleeve,
  cashMinor: number,
  holdings: Holding[],
  prices: Record<string, number>,
): PlannedTrade[] {
  const assets = assetsFor(sleeve);
  const qty = new Map(holdings.map((h) => [h.symbol, h.quantityMicro]));
  const valueOf = (s: string) => Math.floor(((qty.get(s) ?? 0) * prices[s]) / MICRO);
  const total = cashMinor + assets.reduce((a, x) => a + valueOf(x.symbol), 0);
  if (total <= 0) return [];

  const trades: PlannedTrade[] = [];
  let cash = cashMinor;

  for (const a of assets) {
    const target = Math.floor((total * a.targetWeight) / 100);
    const value = valueOf(a.symbol);
    const driftPct = ((value - target) / total) * 100;
    if (driftPct > DRIFT_THRESHOLD_PCT) {
      const amount = value - target;
      const q = Math.floor((amount * MICRO) / prices[a.symbol]);
      if (q > 0) {
        const amountMinor = Math.floor((q * prices[a.symbol]) / MICRO);
        trades.push({ symbol: a.symbol, side: "SELL", quantityMicro: q, priceMinor: prices[a.symbol], amountMinor });
        qty.set(a.symbol, (qty.get(a.symbol) ?? 0) - q);
        cash += amountMinor;
      }
    }
  }

  // Buy toward target, largest shortfall first.
  const shortfalls = assets
    .map((a) => ({ a, gap: Math.floor((total * a.targetWeight) / 100) - valueOf(a.symbol) }))
    .filter((x) => x.gap > 0)
    .sort((x, y) => y.gap - x.gap);
  for (const { a, gap } of shortfalls) {
    const amount = Math.min(gap, cash);
    const q = Math.floor((amount * MICRO) / prices[a.symbol]);
    if (q <= 0) continue;
    const amountMinor = Math.ceil((q * prices[a.symbol]) / MICRO);
    if (amountMinor > cash) continue;
    trades.push({ symbol: a.symbol, side: "BUY", quantityMicro: q, priceMinor: prices[a.symbol], amountMinor });
    cash -= amountMinor;
  }
  return trades;
}
