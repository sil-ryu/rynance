import { db } from "../db";
import { newId, nowIso } from "../ids";
import { DEFAULT_SETTINGS, type Settings } from "../domain/types";
import type { WritableField } from "../domain/settingsPolicy";

export interface UserRow {
  id: string;
  email: string;
  name: string;
  occupation: string | null;
  createdAt: string;
}

export interface PendingChange {
  id: string;
  field: WritableField;
  fromValue: number;
  toValue: number;
  effectiveAt: string;
  createdAt: string;
}

type Row = Record<string, unknown>;

const toUser = (r: Row): UserRow => ({
  id: r.id as string,
  email: r.email as string,
  name: r.name as string,
  occupation: (r.occupation as string | null) ?? null,
  createdAt: r.created_at as string,
});

export function userExists(id: string): boolean {
  return !!db().prepare("SELECT 1 FROM users WHERE id = ?").get(id);
}

export function findUserByEmail(email: string): (UserRow & { passwordHash: string }) | undefined {
  const r = db().prepare("SELECT * FROM users WHERE email = ?").get(email.toLowerCase()) as Row | undefined;
  return r && { ...toUser(r), passwordHash: r.password_hash as string };
}

export function getUser(id: string): UserRow {
  return toUser(db().prepare("SELECT * FROM users WHERE id = ?").get(id) as Row);
}

export function createUser(input: {
  email: string;
  passwordHash: string;
  name: string;
  occupation?: string;
  monthlyIncomeMinor: number;
}): UserRow {
  const id = newId("u");
  const d = db();
  d.prepare("INSERT INTO users (id, email, password_hash, name, occupation, created_at) VALUES (?, ?, ?, ?, ?, ?)").run(
    id, input.email.toLowerCase(), input.passwordHash, input.name, input.occupation ?? null, nowIso(),
  );
  const s = DEFAULT_SETTINGS;
  d.prepare(
    `INSERT INTO settings (user_id, monthly_income_minor, currency, savings_pct, invest_pct, invest_short_pct,
       payday_day, emergency_cooldown_hours, trip_notice_days, trip_max_pct) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
  ).run(id, input.monthlyIncomeMinor, s.currency, s.savingsPct, s.investPct, s.investShortPct, s.paydayDay,
    s.emergencyCooldownHours, s.tripNoticeDays, s.tripMaxPct);
  return getUser(id);
}

export function updateProfile(id: string, patch: { name?: string; occupation?: string }) {
  if (patch.name !== undefined) db().prepare("UPDATE users SET name = ? WHERE id = ?").run(patch.name, id);
  if (patch.occupation !== undefined) db().prepare("UPDATE users SET occupation = ? WHERE id = ?").run(patch.occupation, id);
}

const COLUMN: Record<WritableField, string> = {
  monthlyIncomeMinor: "monthly_income_minor",
  savingsPct: "savings_pct",
  investPct: "invest_pct",
  investShortPct: "invest_short_pct",
  paydayDay: "payday_day",
  emergencyCooldownHours: "emergency_cooldown_hours",
  tripNoticeDays: "trip_notice_days",
  tripMaxPct: "trip_max_pct",
};

function readSettings(userId: string): Settings {
  const r = db().prepare("SELECT * FROM settings WHERE user_id = ?").get(userId) as Row;
  return {
    monthlyIncomeMinor: r.monthly_income_minor as number,
    currency: r.currency as string,
    savingsPct: r.savings_pct as number,
    investPct: r.invest_pct as number,
    investShortPct: r.invest_short_pct as number,
    paydayDay: r.payday_day as number,
    emergencyCooldownHours: r.emergency_cooldown_hours as number,
    tripNoticeDays: r.trip_notice_days as number,
    tripMaxPct: r.trip_max_pct as number,
  };
}

export function writeSettings(userId: string, patch: Partial<Record<WritableField, number>>) {
  for (const [field, value] of Object.entries(patch) as [WritableField, number][]) {
    db().prepare(`UPDATE settings SET ${COLUMN[field]} = ? WHERE user_id = ?`).run(value, userId);
  }
}

/** Current settings, after applying any deferred changes whose delay has elapsed. */
export function getSettings(userId: string, now: Date = new Date()): Settings {
  const due = db()
    .prepare("SELECT * FROM pending_changes WHERE user_id = ? AND effective_at <= ? ORDER BY created_at")
    .all(userId, nowIso(now)) as Row[];
  for (const r of due) {
    writeSettings(userId, { [r.field as WritableField]: r.to_value as number });
    db().prepare("DELETE FROM pending_changes WHERE id = ?").run(r.id as string);
  }
  return readSettings(userId);
}

export function listPendingChanges(userId: string): PendingChange[] {
  return (db().prepare("SELECT * FROM pending_changes WHERE user_id = ? ORDER BY effective_at").all(userId) as Row[]).map(
    (r) => ({
      id: r.id as string,
      field: r.field as WritableField,
      fromValue: r.from_value as number,
      toValue: r.to_value as number,
      effectiveAt: r.effective_at as string,
      createdAt: r.created_at as string,
    }),
  );
}

/** Queue a deferred change, replacing any earlier pending change to the same field. */
export function addPendingChange(userId: string, field: WritableField, from: number, to: number, effectiveAt: Date) {
  db().prepare("DELETE FROM pending_changes WHERE user_id = ? AND field = ?").run(userId, field);
  db().prepare(
    "INSERT INTO pending_changes (id, user_id, field, from_value, to_value, effective_at, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
  ).run(newId("pc"), userId, field, from, to, nowIso(effectiveAt), nowIso());
}

export function deletePendingChange(userId: string, id: string): boolean {
  return db().prepare("DELETE FROM pending_changes WHERE id = ? AND user_id = ?").run(id, userId).changes > 0;
}
