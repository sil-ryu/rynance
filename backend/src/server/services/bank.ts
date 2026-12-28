import { db, tx } from "../db";
import { newId, nowIso } from "../ids";
import { ApiError, notFound } from "../errors";
import { splitIncome } from "../domain/allocation";
import { categorize } from "../domain/categorize";
import { bankProvider, type BankProviderId } from "../providers/bank";
import { getSettings } from "../repos/users";
import { insertIfNew, learnedRules } from "../repos/transactions";
import { post } from "../repos/ledger";
import { rebalance } from "./invest";

type Row = Record<string, unknown>;

export interface BankLinkDto {
  id: string;
  provider: BankProviderId;
  ibanMasked: string;
  status: string;
  lastSyncAt: string | null;
}

export interface AllocationRunDto {
  id: string;
  transactionId: string;
  incomeMinor: number;
  vaultMinor: number;
  investShortMinor: number;
  investLongMinor: number;
  allowanceMinor: number;
  createdAt: string;
}

/** Normalise and validate a Turkish IBAN (TR + 24 digits, mod-97 checksum). */
export function normalizeIban(raw: string): string {
  const iban = raw.replace(/\s+/g, "").toUpperCase();
  if (!/^TR\d{24}$/.test(iban)) throw new ApiError("VALIDATION", "IBAN must be TR followed by 24 digits");
  const rearranged = iban.slice(4) + iban.slice(0, 4);
  const numeric = rearranged.replace(/[A-Z]/g, (c) => String(c.charCodeAt(0) - 55));
  let rem = 0;
  for (const ch of numeric) rem = (rem * 10 + Number(ch)) % 97;
  if (rem !== 1) throw new ApiError("VALIDATION", "IBAN checksum is invalid");
  return iban;
}

export function maskIban(iban: string): string {
  return `${iban.slice(0, 4)} **** **** **** **** ${iban.slice(-4)}`;
}

const toLink = (r: Row): BankLinkDto => ({
  id: r.id as string,
  provider: r.provider as BankProviderId,
  ibanMasked: maskIban(r.iban as string),
  status: r.status as string,
  lastSyncAt: (r.last_sync_at as string | null) ?? null,
});

export const toAllocation = (r: Row): AllocationRunDto => ({
  id: r.id as string,
  transactionId: r.transaction_id as string,
  incomeMinor: r.income_minor as number,
  vaultMinor: r.vault_minor as number,
  investShortMinor: r.invest_short_minor as number,
  investLongMinor: r.invest_long_minor as number,
  allowanceMinor: r.allowance_minor as number,
  createdAt: r.created_at as string,
});

export function listLinks(userId: string): BankLinkDto[] {
  return (db().prepare("SELECT * FROM bank_links WHERE user_id = ? ORDER BY created_at DESC").all(userId) as Row[]).map(toLink);
}

/**
 * One link per user: linking a new account replaces the previous one.
 * Real banks start as NEEDS_CONSENT until the OAuth connect flow stores credentials.
 */
export function linkAccount(userId: string, provider: BankProviderId, rawIban: string, sealedCredentials?: string): BankLinkDto {
  const iban = normalizeIban(rawIban);
  const id = newId("bl");
  const status = provider === "mock" || sealedCredentials ? "ACTIVE" : "NEEDS_CONSENT";
  tx(() => {
    db().prepare("DELETE FROM bank_links WHERE user_id = ?").run(userId);
    db().prepare("INSERT INTO bank_links (id, user_id, provider, iban, status, credentials, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)")
      .run(id, userId, provider, iban, status, sealedCredentials ?? null, nowIso());
  });
  return toLink(db().prepare("SELECT * FROM bank_links WHERE id = ?").get(id) as Row);
}

function saveCredentials(linkId: string, sealed: string | null) {
  db().prepare("UPDATE bank_links SET credentials = ?, status = ? WHERE id = ?")
    .run(sealed, sealed ? "ACTIVE" : "NEEDS_CONSENT", linkId);
}

export function currentLink(userId: string): { provider: string; iban: string } | undefined {
  return db().prepare("SELECT provider, iban FROM bank_links WHERE user_id = ?").get(userId) as { provider: string; iban: string } | undefined;
}

export function unlinkAccount(userId: string, id: string) {
  const res = db().prepare("DELETE FROM bank_links WHERE id = ? AND user_id = ?").run(id, userId);
  if (!res.changes) throw notFound("Bank link");
}

/**
 * Pull new transactions, then for each one:
 *  - salary/income → split into VAULT / INVEST_SHORT / INVEST_LONG / ALLOWANCE
 *  - spending      → debit ALLOWANCE
 * Finally auto-invest any newly allocated cash.
 */
export async function syncBank(userId: string, now: Date = new Date()) {
  const link = db().prepare("SELECT * FROM bank_links WHERE user_id = ?").get(userId) as Row | undefined;
  if (!link) throw new ApiError("CONFLICT", "Link a bank account first");
  if (link.status === "NEEDS_CONSENT") {
    throw new ApiError("CONFLICT", "Connect your Kuveyt Türk account first (Codex → Bank → Connect).");
  }

  const settings = getSettings(userId, now);
  const fetched = await bankProvider(link.provider as string).fetchTransactions(
    { id: link.id as string, iban: link.iban as string, credentials: (link.credentials as string | null) ?? null },
    {
      now,
      since: link.last_sync_at ? new Date(link.last_sync_at as string) : null,
      monthlyIncomeMinor: settings.monthlyIncomeMinor,
      paydayDay: settings.paydayDay,
      saveCredentials: (sealed) => saveCredentials(link.id as string, sealed),
    },
  );

  const rules = learnedRules(userId);
  const allocations: AllocationRunDto[] = [];
  let imported = 0;

  tx(() => {
    for (const bt of [...fetched].sort((a, b) => a.bookedAt.localeCompare(b.bookedAt))) {
      const { merchant, category } = categorize(bt.description, bt.amountMinor, rules);
      const t = insertIfNew(userId, { ...bt, merchant, category });
      if (!t) continue;
      imported++;
      const at = new Date(t.bookedAt);

      if (t.amountMinor > 0 && t.category === "INCOME") {
        const split = splitIncome(t.amountMinor, settings);
        const run: AllocationRunDto = { id: newId("a"), transactionId: t.id, incomeMinor: t.amountMinor, ...split, createdAt: t.bookedAt };
        db().prepare(
          `INSERT INTO allocation_runs (id, user_id, transaction_id, income_minor, vault_minor, invest_short_minor,
             invest_long_minor, allowance_minor, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`,
        ).run(run.id, userId, t.id, run.incomeMinor, run.vaultMinor, run.investShortMinor, run.investLongMinor, run.allowanceMinor, run.createdAt);
        post(userId, "VAULT", split.vaultMinor, "allocation", run.id, at);
        post(userId, "INVEST_SHORT", split.investShortMinor, "allocation", run.id, at);
        post(userId, "INVEST_LONG", split.investLongMinor, "allocation", run.id, at);
        post(userId, "ALLOWANCE", split.allowanceMinor, "allocation", run.id, at);
        allocations.push(run);
      } else {
        // Spending (negative) or a non-salary inflow such as a refund (positive).
        post(userId, "ALLOWANCE", t.amountMinor, t.amountMinor < 0 ? "spend" : "income", t.id, at);
      }
    }
    db().prepare("UPDATE bank_links SET last_sync_at = ? WHERE id = ?").run(nowIso(now), link.id as string);
  });

  if (allocations.length) rebalance(userId, now);
  return { imported, allocations };
}

export function listAllocations(userId: string): AllocationRunDto[] {
  return (db().prepare("SELECT * FROM allocation_runs WHERE user_id = ? ORDER BY created_at DESC").all(userId) as Row[]).map(toAllocation);
}
