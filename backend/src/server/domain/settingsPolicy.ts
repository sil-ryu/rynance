import type { Settings } from "./types";
import { ruleViolation } from "../errors";

/** Settings a user may change through PATCH /settings. */
export type WritableField =
  | "monthlyIncomeMinor" | "savingsPct" | "investPct" | "investShortPct" | "paydayDay"
  | "emergencyCooldownHours" | "tripNoticeDays" | "tripMaxPct";

export const LOOSENING_DELAY_DAYS = 7;

/**
 * Which direction weakens the user's protection against themselves.
 * Loosening changes are queued for LOOSENING_DELAY_DAYS; tightening applies instantly.
 */
const WEAKER_WHEN: Partial<Record<WritableField, "lower" | "higher">> = {
  savingsPct: "lower",
  investPct: "lower",
  emergencyCooldownHours: "lower",
  tripNoticeDays: "lower",
  tripMaxPct: "higher",
};

export function isLoosening(field: WritableField, from: number, to: number): boolean {
  const dir = WEAKER_WHEN[field];
  if (!dir) return false;
  return dir === "lower" ? to < from : to > from;
}

export interface Plan {
  immediate: Partial<Record<WritableField, number>>;
  deferred: { field: WritableField; from: number; to: number }[];
}

export function planSettingsChange(current: Settings, patch: Partial<Record<WritableField, number>>): Plan {
  const plan: Plan = { immediate: {}, deferred: [] };
  for (const [key, to] of Object.entries(patch) as [WritableField, number | undefined][]) {
    if (to === undefined) continue;
    const from = current[key];
    if (from === to) continue;
    if (isLoosening(key, from, to)) plan.deferred.push({ field: key, from, to });
    else plan.immediate[key] = to;
  }
  return plan;
}

export function assertValidSplit(s: Pick<Settings, "savingsPct" | "investPct">) {
  if (s.savingsPct + s.investPct > 90) {
    throw ruleViolation("Savings + invest cannot exceed 90% — keep at least 10% as allowance to live on.");
  }
}
