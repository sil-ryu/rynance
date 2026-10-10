import { db } from "../db";
import { newId, nowIso } from "../ids";
import { BUCKETS, type Bucket } from "../domain/types";

export type LedgerKind = "allocation" | "spend" | "unlock" | "trade" | "harvest" | "income";

export function post(userId: string, bucket: Bucket, amountMinor: number, kind: LedgerKind, ref?: string, at: Date = new Date()) {
  if (amountMinor === 0) return;
  db().prepare(
    "INSERT INTO ledger_entries (id, user_id, bucket, amount_minor, kind, ref, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
  ).run(newId("le"), userId, bucket, amountMinor, kind, ref ?? null, nowIso(at));
}

/** Move money between envelopes as a balanced pair of entries. */
export function move(userId: string, from: Bucket, to: Bucket, amountMinor: number, kind: LedgerKind, ref?: string) {
  post(userId, from, -amountMinor, kind, ref);
  post(userId, to, amountMinor, kind, ref);
}

export function balances(userId: string): Record<Bucket, number> {
  const rows = db()
    .prepare("SELECT bucket, SUM(amount_minor) AS total FROM ledger_entries WHERE user_id = ? GROUP BY bucket")
    .all(userId) as { bucket: Bucket; total: number }[];
  const out = Object.fromEntries(BUCKETS.map((b) => [b, 0])) as Record<Bucket, number>;
  for (const r of rows) out[r.bucket] = r.total;
  return out;
}

export function balance(userId: string, bucket: Bucket): number {
  const r = db()
    .prepare("SELECT COALESCE(SUM(amount_minor), 0) AS total FROM ledger_entries WHERE user_id = ? AND bucket = ?")
    .get(userId, bucket) as { total: number };
  return r.total;
}
