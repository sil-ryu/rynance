import { db, tx } from "../db";
import { newId, nowIso } from "../ids";
import { notFound, ruleViolation } from "../errors";
import { evaluateUnlock, isNewYearWindow, NEW_YEAR_WINDOW, type UnlockInput } from "../domain/vaultRules";
import type { UnlockReason, UnlockStatus } from "../domain/types";
import { balance, move } from "../repos/ledger";
import { getSettings } from "../repos/users";

type Row = Record<string, unknown>;

export interface UnlockRequestDto {
  id: string;
  reason: UnlockReason;
  amountMinor: number;
  note: string;
  tripStartDate: string | null;
  status: UnlockStatus;
  availableAt: string;
  createdAt: string;
  resolvedAt: string | null;
}

const toRequest = (r: Row): UnlockRequestDto => ({
  id: r.id as string,
  reason: r.reason as UnlockReason,
  amountMinor: r.amount_minor as number,
  note: r.note as string,
  tripStartDate: (r.trip_start_date as string | null) ?? null,
  status: r.status as UnlockStatus,
  availableAt: r.available_at as string,
  createdAt: r.created_at as string,
  resolvedAt: (r.resolved_at as string | null) ?? null,
});

function findRequest(userId: string, id: string): UnlockRequestDto {
  const r = db().prepare("SELECT * FROM unlock_requests WHERE id = ? AND user_id = ?").get(id, userId) as Row | undefined;
  if (!r) throw notFound("Unlock request");
  return toRequest(r);
}

export function activeUnlock(userId: string): UnlockRequestDto | null {
  const r = db().prepare("SELECT * FROM unlock_requests WHERE user_id = ? AND status = 'PENDING'").get(userId) as Row | undefined;
  return r ? toRequest(r) : null;
}

export function getVault(userId: string, now: Date = new Date()) {
  const s = getSettings(userId, now);
  const requests = (db()
    .prepare("SELECT * FROM unlock_requests WHERE user_id = ? ORDER BY created_at DESC LIMIT 50")
    .all(userId) as Row[]).map(toRequest);
  return {
    balanceMinor: balance(userId, "VAULT"),
    requests,
    rules: {
      emergencyCooldownHours: s.emergencyCooldownHours,
      tripNoticeDays: s.tripNoticeDays,
      tripMaxPct: s.tripMaxPct,
      newYearWindow: NEW_YEAR_WINDOW,
      newYearOpenNow: isNewYearWindow(now),
    },
  };
}

export function requestUnlock(userId: string, input: UnlockInput, now: Date = new Date()): UnlockRequestDto {
  return tx(() => {
    const { availableAt } = evaluateUnlock(input, {
      now,
      vaultBalanceMinor: balance(userId, "VAULT"),
      hasPendingRequest: activeUnlock(userId) !== null,
      settings: getSettings(userId, now),
    });
    const id = newId("ur");
    db().prepare(
      `INSERT INTO unlock_requests (id, user_id, reason, amount_minor, note, trip_start_date, status, available_at, created_at)
       VALUES (?, ?, ?, ?, ?, ?, 'PENDING', ?, ?)`,
    ).run(id, userId, input.reason, input.amountMinor, input.note.trim(), input.tripStartDate ?? null, nowIso(availableAt), nowIso(now));
    return findRequest(userId, id);
  });
}

/** Moves the requested amount from the vault into the allowance once the waiting period is over. */
export function releaseUnlock(userId: string, id: string, now: Date = new Date()): UnlockRequestDto {
  return tx(() => {
    const req = findRequest(userId, id);
    if (req.status !== "PENDING") throw ruleViolation(`This request is already ${req.status.toLowerCase()}.`);
    if (Date.parse(req.availableAt) > now.getTime()) {
      throw ruleViolation(`Still locked. Funds become available at ${req.availableAt}.`);
    }
    const vault = balance(userId, "VAULT");
    if (req.amountMinor > vault) throw ruleViolation("Vault balance is lower than the requested amount.");
    move(userId, "VAULT", "ALLOWANCE", req.amountMinor, "unlock", req.id);
    db().prepare("UPDATE unlock_requests SET status = 'RELEASED', resolved_at = ? WHERE id = ?").run(nowIso(now), id);
    return findRequest(userId, id);
  });
}

export function cancelUnlock(userId: string, id: string, now: Date = new Date()): UnlockRequestDto {
  const req = findRequest(userId, id);
  if (req.status !== "PENDING") throw ruleViolation(`This request is already ${req.status.toLowerCase()}.`);
  db().prepare("UPDATE unlock_requests SET status = 'CANCELLED', resolved_at = ? WHERE id = ?").run(nowIso(now), id);
  return findRequest(userId, id);
}
