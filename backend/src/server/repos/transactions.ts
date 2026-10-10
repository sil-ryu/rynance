import { db } from "../db";
import { newId } from "../ids";
import { merchantKey } from "../domain/categorize";
import type { Category, Tx } from "../domain/types";

type Row = Record<string, unknown>;

const toTx = (r: Row): Tx => ({
  id: r.id as string,
  bookedAt: r.booked_at as string,
  amountMinor: r.amount_minor as number,
  description: r.description as string,
  merchant: r.merchant as string,
  category: r.category as Category,
});

/** Inserts a transaction unless its external id was already imported. Returns it only if new. */
export function insertIfNew(userId: string, t: Omit<Tx, "id"> & { externalId: string }): Tx | undefined {
  const id = newId("t");
  const res = db().prepare(
    `INSERT OR IGNORE INTO transactions (id, user_id, external_id, booked_at, amount_minor, description, merchant, category)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
  ).run(id, userId, t.externalId, t.bookedAt, t.amountMinor, t.description, t.merchant, t.category);
  return res.changes > 0 ? { id, ...t } : undefined;
}

export function listTransactions(
  userId: string,
  opts: { limit: number; before?: string; category?: Category },
): Tx[] {
  const where = ["user_id = ?"];
  const args: (string | number)[] = [userId];
  if (opts.before) {
    where.push("booked_at < ?");
    args.push(opts.before);
  }
  if (opts.category) {
    where.push("category = ?");
    args.push(opts.category);
  }
  args.push(opts.limit);
  return (db()
    .prepare(`SELECT * FROM transactions WHERE ${where.join(" AND ")} ORDER BY booked_at DESC LIMIT ?`)
    .all(...args) as Row[]).map(toTx);
}

export function transactionsBetween(userId: string, fromIso: string, toIso: string): Tx[] {
  return (db()
    .prepare("SELECT * FROM transactions WHERE user_id = ? AND booked_at >= ? AND booked_at < ? ORDER BY booked_at")
    .all(userId, fromIso, toIso) as Row[]).map(toTx);
}

export function getTransaction(userId: string, id: string): Tx | undefined {
  const r = db().prepare("SELECT * FROM transactions WHERE id = ? AND user_id = ?").get(id, userId) as Row | undefined;
  return r && toTx(r);
}

/**
 * Recategorise a transaction and remember the choice for this merchant — the user teaching
 * the categoriser. Applies retroactively to the same merchant's other transactions.
 */
export function recategorize(userId: string, tx: Tx, category: Category): Tx {
  const key = merchantKey(tx.description);
  const d = db();
  d.prepare(
    "INSERT INTO merchant_rules (user_id, merchant, category) VALUES (?, ?, ?) ON CONFLICT(user_id, merchant) DO UPDATE SET category = excluded.category",
  ).run(userId, key, category);
  const sameMerchant = d.prepare("SELECT id, description FROM transactions WHERE user_id = ?").all(userId) as Row[];
  const update = d.prepare("UPDATE transactions SET category = ? WHERE id = ?");
  for (const r of sameMerchant) {
    if (merchantKey(r.description as string) === key) update.run(category, r.id as string);
  }
  return { ...tx, category };
}

export function learnedRules(userId: string): Map<string, Category> {
  const rows = db().prepare("SELECT merchant, category FROM merchant_rules WHERE user_id = ?").all(userId) as Row[];
  return new Map(rows.map((r) => [r.merchant as string, r.category as Category]));
}
