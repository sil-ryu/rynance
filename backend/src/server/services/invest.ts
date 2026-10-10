import { db, tx } from "../db";
import { newId, nowIso } from "../ids";
import { MICRO } from "../money";
import { assetsFor, planRebalance, UNIVERSE } from "../domain/strategy";
import { SLEEVES, type Bucket, type Sleeve } from "../domain/types";
import { pricesFor } from "../providers/market";
import { balance, post } from "../repos/ledger";

type Row = Record<string, unknown>;

const BUCKET: Record<Sleeve, Bucket> = { SHORT: "INVEST_SHORT", LONG: "INVEST_LONG" };

interface Position {
  symbol: string;
  quantityMicro: number;
  costMinor: number;
}

function positions(userId: string, sleeve: Sleeve): Position[] {
  return (db().prepare("SELECT * FROM positions WHERE user_id = ? AND sleeve = ?").all(userId, sleeve) as Row[]).map((r) => ({
    symbol: r.symbol as string,
    quantityMicro: r.quantity_micro as number,
    costMinor: r.cost_minor as number,
  }));
}

function upsertPosition(userId: string, sleeve: Sleeve, p: Position) {
  db().prepare(
    `INSERT INTO positions (user_id, sleeve, symbol, quantity_micro, cost_minor) VALUES (?, ?, ?, ?, ?)
     ON CONFLICT(user_id, sleeve, symbol) DO UPDATE SET quantity_micro = excluded.quantity_micro, cost_minor = excluded.cost_minor`,
  ).run(userId, sleeve, p.symbol, p.quantityMicro, p.costMinor);
}

function recordTrade(userId: string, sleeve: Sleeve, symbol: string, side: "BUY" | "SELL", q: number, price: number, amount: number, now: Date) {
  db().prepare(
    "INSERT INTO trades (id, user_id, sleeve, symbol, side, quantity_micro, price_minor, amount_minor, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
  ).run(newId("tr"), userId, sleeve, symbol, side, q, price, amount, nowIso(now));
}

const valueOf = (qMicro: number, price: number) => Math.floor((qMicro * price) / MICRO);

export function sleeveValueMinor(userId: string, sleeve: Sleeve, now: Date = new Date()): number {
  const prices = pricesFor(assetsFor(sleeve).map((a) => a.symbol), now);
  const held = positions(userId, sleeve).reduce((a, p) => a + valueOf(p.quantityMicro, prices[p.symbol]), 0);
  return balance(userId, BUCKET[sleeve]) + held;
}

export function portfolio(userId: string, now: Date = new Date()) {
  const prices = pricesFor(UNIVERSE.map((a) => a.symbol), now);
  const sleeves = SLEEVES.map((sleeve) => {
    const held = new Map(positions(userId, sleeve).map((p) => [p.symbol, p]));
    const cashMinor = balance(userId, BUCKET[sleeve]);
    const rows = assetsFor(sleeve).map((a) => {
      const p = held.get(a.symbol);
      const q = p?.quantityMicro ?? 0;
      return {
        symbol: a.symbol,
        name: a.name,
        quantity: q / MICRO,
        priceMinor: prices[a.symbol],
        valueMinor: valueOf(q, prices[a.symbol]),
        costMinor: p?.costMinor ?? 0,
        targetWeight: a.targetWeight,
        weight: 0,
      };
    });
    const invested = rows.reduce((a, r) => a + r.valueMinor, 0);
    for (const r of rows) r.weight = invested ? Math.round((r.valueMinor / invested) * 1000) / 10 : 0;
    const costMinor = rows.reduce((a, r) => a + r.costMinor, 0);
    const pnlMinor = invested - costMinor;
    return {
      sleeve,
      cashMinor,
      valueMinor: cashMinor + invested,
      costMinor,
      pnlMinor,
      pnlPct: costMinor ? Math.round((pnlMinor / costMinor) * 10000) / 100 : 0,
      positions: rows,
    };
  });
  const last = db().prepare("SELECT MAX(created_at) AS at FROM trades WHERE user_id = ?").get(userId) as { at: string | null };
  return { mode: "paper" as const, sleeves, lastRebalanceAt: last.at };
}

/** Invest idle cash and correct drift in both sleeves (paper broker: fills instantly at the current price). */
export function rebalance(userId: string, now: Date = new Date()) {
  const executed: { sleeve: Sleeve; symbol: string; side: "BUY" | "SELL"; quantity: number; priceMinor: number; amountMinor: number }[] = [];
  tx(() => {
    for (const sleeve of SLEEVES) {
      const bucket = BUCKET[sleeve];
      const current = positions(userId, sleeve);
      const prices = pricesFor(assetsFor(sleeve).map((a) => a.symbol), now);
      const plan = planRebalance(sleeve, balance(userId, bucket), current, prices);
      const bySymbol = new Map(current.map((p) => [p.symbol, { ...p }]));
      for (const t of plan) {
        const p = bySymbol.get(t.symbol) ?? { symbol: t.symbol, quantityMicro: 0, costMinor: 0 };
        if (t.side === "BUY") {
          p.quantityMicro += t.quantityMicro;
          p.costMinor += t.amountMinor;
          post(userId, bucket, -t.amountMinor, "trade", t.symbol, now);
        } else {
          const soldCost = Math.round((p.costMinor * t.quantityMicro) / p.quantityMicro);
          p.quantityMicro -= t.quantityMicro;
          p.costMinor -= soldCost;
          post(userId, bucket, t.amountMinor, "trade", t.symbol, now);
        }
        bySymbol.set(t.symbol, p);
        upsertPosition(userId, sleeve, p);
        recordTrade(userId, sleeve, t.symbol, t.side, t.quantityMicro, t.priceMinor, t.amountMinor, now);
        executed.push({ sleeve, symbol: t.symbol, side: t.side, quantity: t.quantityMicro / MICRO, priceMinor: t.priceMinor, amountMinor: t.amountMinor });
      }
    }
  });
  return { trades: executed };
}

/**
 * The "quick money" mechanic: sell only the gains of the SHORT sleeve (principal stays invested)
 * and pay them into the allowance.
 */
export function harvest(userId: string, now: Date = new Date()) {
  let harvestedMinor = 0;
  tx(() => {
    const prices = pricesFor(assetsFor("SHORT").map((a) => a.symbol), now);
    for (const p of positions(userId, "SHORT")) {
      const price = prices[p.symbol];
      const gain = valueOf(p.quantityMicro, price) - p.costMinor;
      if (gain < 100) continue; // ignore gains under ₺1
      const q = Math.min(p.quantityMicro, Math.floor((gain * MICRO) / price));
      const amount = valueOf(q, price);
      if (q <= 0 || amount <= 0) continue;
      upsertPosition(userId, "SHORT", { ...p, quantityMicro: p.quantityMicro - q });
      recordTrade(userId, "SHORT", p.symbol, "SELL", q, price, amount, now);
      post(userId, "ALLOWANCE", amount, "harvest", p.symbol, now);
      harvestedMinor += amount;
    }
  });
  return { harvestedMinor };
}
