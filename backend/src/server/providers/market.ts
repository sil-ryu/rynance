/**
 * Price source for the paper broker. Synthetic but plausible: a deterministic daily random
 * walk per symbol with TRY-nominal drift. Swap for a real market-data feed alongside a real
 * broker adapter.
 */

const DAY_MS = 86_400_000;
const EPOCH = Date.UTC(2026, 0, 1);

/** [start price in minor units, annual drift, daily volatility] */
const PARAMS: Record<string, [number, number, number]> = {
  "MONEY-MKT": [1_000, 0.4, 0.0002],
  "SUKUK-S": [2_500, 0.36, 0.001],
  "GLOBAL-EQ": [45_000, 0.3, 0.012],
  "TR-EQ": [12_000, 0.32, 0.016],
  GOLD: [380_000, 0.28, 0.01],
};

function noise(symbol: string, day: number): number {
  let h = 2166136261 ^ day;
  for (let i = 0; i < symbol.length; i++) h = Math.imul(h ^ symbol.charCodeAt(i), 16777619);
  h = Math.imul(h ^ (h >>> 13), 0x5bd1e995);
  const u1 = ((h >>> 0) % 1_000_000) / 1_000_000 + 1e-9;
  const u2 = (((h >>> 0) * 2654435761) % 1_000_000) / 1_000_000;
  return Math.sqrt(-2 * Math.log(u1)) * Math.cos(2 * Math.PI * u2); // Box–Muller
}

export function priceOf(symbol: string, at: Date = new Date()): number {
  const p = PARAMS[symbol];
  if (!p) throw new Error(`No price for ${symbol}`);
  const [start, drift, vol] = p;
  const days = Math.max(0, Math.floor((at.getTime() - EPOCH) / DAY_MS));
  let logP = Math.log(start);
  const mu = Math.log(1 + drift) / 365 - (vol * vol) / 2;
  for (let d = 1; d <= days; d++) logP += mu + vol * noise(symbol, d);
  return Math.max(1, Math.round(Math.exp(logP)));
}

export function pricesFor(symbols: string[], at: Date = new Date()): Record<string, number> {
  return Object.fromEntries(symbols.map((s) => [s, priceOf(s, at)]));
}
