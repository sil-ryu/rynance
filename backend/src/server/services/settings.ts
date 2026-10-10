import { tx } from "../db";
import { assertValidSplit, LOOSENING_DELAY_DAYS, planSettingsChange, type WritableField } from "../domain/settingsPolicy";
import type { Settings } from "../domain/types";
import { addPendingChange, getSettings, getUser, listPendingChanges, updateProfile, writeSettings } from "../repos/users";

export const settingsDto = (s: Settings) => ({ ...s, allowancePct: 100 - s.savingsPct - s.investPct });

export function me(userId: string, now: Date = new Date()) {
  const settings = getSettings(userId, now);
  return { user: getUser(userId), settings: settingsDto(settings), pendingChanges: listPendingChanges(userId) };
}

export function updateSettings(
  userId: string,
  patch: Partial<Record<WritableField, number>> & { name?: string; occupation?: string },
  now: Date = new Date(),
) {
  const { name, occupation, ...numeric } = patch;
  return tx(() => {
    const current = getSettings(userId, now);
    const plan = planSettingsChange(current, numeric);

    // Both the immediate state and the eventual state must leave a livable allowance.
    const immediate = { ...current, ...plan.immediate };
    assertValidSplit(immediate);
    const eventual = { ...immediate, ...Object.fromEntries(plan.deferred.map((d) => [d.field, d.to])) };
    assertValidSplit(eventual);

    updateProfile(userId, { name, occupation });
    writeSettings(userId, plan.immediate);
    const effectiveAt = new Date(now.getTime() + LOOSENING_DELAY_DAYS * 86_400_000);
    for (const d of plan.deferred) addPendingChange(userId, d.field, d.from, d.to, effectiveAt);

    return {
      settings: settingsDto(getSettings(userId, now)),
      pendingChanges: listPendingChanges(userId),
      applied: Object.keys(plan.immediate),
      deferred: plan.deferred.map((d) => d.field),
    };
  });
}
