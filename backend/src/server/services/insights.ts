import { db } from "../db";
import { analyzeMonth, monthOf, type MonthInsights } from "../domain/insights";
import type { Tx } from "../domain/types";
import { transactionsBetween } from "../repos/transactions";
import { monthRange } from "../time";

export function allowanceBudget(userId: string, month: string): number {
  const [from, to] = monthRange(month);
  const r = db()
    .prepare("SELECT COALESCE(SUM(allowance_minor), 0) AS total FROM allocation_runs WHERE user_id = ? AND created_at >= ? AND created_at < ?")
    .get(userId, from, to) as { total: number };
  return r.total;
}

export function monthInsights(userId: string, month: string, now: Date = new Date()): MonthInsights {
  const [from, to] = monthRange(month);
  return analyzeMonth(transactionsBetween(userId, from, to), month, allowanceBudget(userId, month), now);
}

/** Adds the `impulse` flag to transactions, analysing each month they span once. */
export function withImpulseFlags(userId: string, txs: Tx[], now: Date = new Date()) {
  const months = new Set(txs.map((t) => monthOf(new Date(t.bookedAt))));
  const flagged = new Set<string>();
  for (const m of months) for (const id of monthInsights(userId, m, now).impulseTxIds) flagged.add(id);
  return txs.map((t) => ({ ...t, impulse: flagged.has(t.id) }));
}
