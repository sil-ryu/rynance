import { ruleViolation } from "../errors";
import { percentOf } from "../money";
import type { Settings, UnlockReason } from "./types";

export const NEW_YEAR_WINDOW = { start: "12-31", end: "01-07" } as const;
export const TRIP_RELEASE_DAYS_BEFORE = 2;
export const MIN_NOTE_LENGTH = 10;

const DAY_MS = 86_400_000;
const ISTANBUL_OFFSET_MS = 3 * 3_600_000;

/** New Year window: Dec 31 through Jan 7, Istanbul time (UTC+3, no DST). */
export function isNewYearWindow(now: Date): boolean {
  const ist = new Date(now.getTime() + ISTANBUL_OFFSET_MS);
  const m = ist.getUTCMonth() + 1;
  const d = ist.getUTCDate();
  return (m === 12 && d === 31) || (m === 1 && d <= 7);
}

function startOfUtcDay(d: Date): number {
  return Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate());
}

export interface UnlockInput {
  reason: UnlockReason;
  amountMinor: number;
  note: string;
  tripStartDate?: string;
}

export interface UnlockContext {
  now: Date;
  vaultBalanceMinor: number;
  hasPendingRequest: boolean;
  settings: Pick<Settings, "emergencyCooldownHours" | "tripNoticeDays" | "tripMaxPct">;
}

/** Validates an unlock request and returns when the funds become releasable. */
export function evaluateUnlock(input: UnlockInput, ctx: UnlockContext): { availableAt: Date } {
  const { now, settings } = ctx;
  if (ctx.hasPendingRequest) throw ruleViolation("You already have a pending unlock request. Cancel it or wait.");
  if (!Number.isInteger(input.amountMinor) || input.amountMinor <= 0) throw ruleViolation("Amount must be positive.");
  if (input.amountMinor > ctx.vaultBalanceMinor) throw ruleViolation("Amount exceeds your vault balance.");
  if (input.note.trim().length < MIN_NOTE_LENGTH) {
    throw ruleViolation(`Explain why in at least ${MIN_NOTE_LENGTH} characters — writing it down is part of the lock.`);
  }

  switch (input.reason) {
    case "EMERGENCY":
      return { availableAt: new Date(now.getTime() + settings.emergencyCooldownHours * 3_600_000) };

    case "NEW_YEAR":
      if (!isNewYearWindow(now)) {
        throw ruleViolation("The New Year window opens on Dec 31 and closes on Jan 7.");
      }
      return { availableAt: now };

    case "TRIP": {
      if (!input.tripStartDate || !/^\d{4}-\d{2}-\d{2}$/.test(input.tripStartDate)) {
        throw ruleViolation("A trip needs a start date (YYYY-MM-DD).");
      }
      const trip = Date.parse(`${input.tripStartDate}T00:00:00Z`);
      if (Number.isNaN(trip)) throw ruleViolation("Invalid trip start date.");
      const earliest = startOfUtcDay(now) + settings.tripNoticeDays * DAY_MS;
      if (trip < earliest) {
        throw ruleViolation(`Trips must be planned at least ${settings.tripNoticeDays} days ahead.`);
      }
      const cap = percentOf(ctx.vaultBalanceMinor, settings.tripMaxPct);
      if (input.amountMinor > cap) {
        throw ruleViolation(`A single trip can use at most ${settings.tripMaxPct}% of your vault.`);
      }
      return { availableAt: new Date(trip - TRIP_RELEASE_DAYS_BEFORE * DAY_MS) };
    }
  }
}
