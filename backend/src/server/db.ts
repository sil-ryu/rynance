import { DatabaseSync } from "node:sqlite";
import { mkdirSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { env } from "./env";

/**
 * Ordered, append-only schema migrations. Never edit a shipped entry — add a new one.
 * Money columns are INTEGER minor units (kuruş); quantities are INTEGER micro-units.
 */
const MIGRATIONS: string[] = [
  `
  CREATE TABLE users (
    id            TEXT PRIMARY KEY,
    email         TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    name          TEXT NOT NULL,
    occupation    TEXT,
    created_at    TEXT NOT NULL
  );

  CREATE TABLE settings (
    user_id                  TEXT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    monthly_income_minor     INTEGER NOT NULL,
    currency                 TEXT NOT NULL DEFAULT 'TRY',
    savings_pct              INTEGER NOT NULL DEFAULT 50,
    invest_pct               INTEGER NOT NULL DEFAULT 20,
    invest_short_pct         INTEGER NOT NULL DEFAULT 30,
    payday_day               INTEGER NOT NULL DEFAULT 1,
    emergency_cooldown_hours INTEGER NOT NULL DEFAULT 12,
    trip_notice_days         INTEGER NOT NULL DEFAULT 7,
    trip_max_pct             INTEGER NOT NULL DEFAULT 30
  );

  CREATE TABLE pending_changes (
    id           TEXT PRIMARY KEY,
    user_id      TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    field        TEXT NOT NULL,
    from_value   INTEGER NOT NULL,
    to_value     INTEGER NOT NULL,
    effective_at TEXT NOT NULL,
    created_at   TEXT NOT NULL
  );

  CREATE TABLE bank_links (
    id           TEXT PRIMARY KEY,
    user_id      TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider     TEXT NOT NULL,
    iban         TEXT NOT NULL,
    status       TEXT NOT NULL DEFAULT 'ACTIVE',
    credentials  TEXT,
    last_sync_at TEXT,
    created_at   TEXT NOT NULL
  );

  CREATE TABLE transactions (
    id           TEXT PRIMARY KEY,
    user_id      TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    external_id  TEXT NOT NULL,
    booked_at    TEXT NOT NULL,
    amount_minor INTEGER NOT NULL,
    description  TEXT NOT NULL,
    merchant     TEXT NOT NULL,
    category     TEXT NOT NULL,
    UNIQUE (user_id, external_id)
  );
  CREATE INDEX idx_tx_user_booked ON transactions(user_id, booked_at DESC);

  -- Per-user learned merchant -> category rules (taught by recategorising).
  CREATE TABLE merchant_rules (
    user_id  TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    merchant TEXT NOT NULL,
    category TEXT NOT NULL,
    PRIMARY KEY (user_id, merchant)
  );

  -- Envelope ledger: a bucket's balance is the sum of its entries.
  CREATE TABLE ledger_entries (
    id           TEXT PRIMARY KEY,
    user_id      TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    bucket       TEXT NOT NULL,
    amount_minor INTEGER NOT NULL,
    kind         TEXT NOT NULL,
    ref          TEXT,
    created_at   TEXT NOT NULL
  );
  CREATE INDEX idx_ledger_user_bucket ON ledger_entries(user_id, bucket);

  CREATE TABLE allocation_runs (
    id                 TEXT PRIMARY KEY,
    user_id            TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    transaction_id     TEXT NOT NULL UNIQUE REFERENCES transactions(id) ON DELETE CASCADE,
    income_minor       INTEGER NOT NULL,
    vault_minor        INTEGER NOT NULL,
    invest_short_minor INTEGER NOT NULL,
    invest_long_minor  INTEGER NOT NULL,
    allowance_minor    INTEGER NOT NULL,
    created_at         TEXT NOT NULL
  );

  CREATE TABLE unlock_requests (
    id              TEXT PRIMARY KEY,
    user_id         TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reason          TEXT NOT NULL,
    amount_minor    INTEGER NOT NULL,
    note            TEXT NOT NULL,
    trip_start_date TEXT,
    status          TEXT NOT NULL,
    available_at    TEXT NOT NULL,
    created_at      TEXT NOT NULL,
    resolved_at     TEXT
  );

  CREATE TABLE positions (
    user_id         TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    sleeve          TEXT NOT NULL,
    symbol          TEXT NOT NULL,
    quantity_micro  INTEGER NOT NULL,
    cost_minor      INTEGER NOT NULL,
    PRIMARY KEY (user_id, sleeve, symbol)
  );

  CREATE TABLE trades (
    id             TEXT PRIMARY KEY,
    user_id        TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    sleeve         TEXT NOT NULL,
    symbol         TEXT NOT NULL,
    side           TEXT NOT NULL,
    quantity_micro INTEGER NOT NULL,
    price_minor    INTEGER NOT NULL,
    amount_minor   INTEGER NOT NULL,
    created_at     TEXT NOT NULL
  );
  `,
];

function migrate(db: DatabaseSync) {
  db.exec("PRAGMA journal_mode = WAL; PRAGMA foreign_keys = ON;");
  const version = (db.prepare("PRAGMA user_version").get() as { user_version: number }).user_version;
  for (let i = version; i < MIGRATIONS.length; i++) {
    db.exec("BEGIN");
    try {
      db.exec(MIGRATIONS[i]);
      db.exec(`PRAGMA user_version = ${i + 1}`);
      db.exec("COMMIT");
    } catch (e) {
      db.exec("ROLLBACK");
      throw e;
    }
  }
}

export function openDatabase(path: string): DatabaseSync {
  if (path !== ":memory:") mkdirSync(dirname(resolve(path)), { recursive: true });
  const db = new DatabaseSync(path);
  migrate(db);
  return db;
}

// Survive Next.js dev hot-reloads without opening a new handle per reload.
const g = globalThis as unknown as { __rynanceDb?: DatabaseSync };

export function db(): DatabaseSync {
  g.__rynanceDb ??= openDatabase(env().databasePath);
  return g.__rynanceDb;
}

/** Test hook: swap in an isolated database. */
export function setDatabase(next: DatabaseSync) {
  g.__rynanceDb = next;
}

export function tx<T>(fn: () => T): T {
  const d = db();
  d.exec("BEGIN IMMEDIATE");
  try {
    const out = fn();
    d.exec("COMMIT");
    return out;
  } catch (e) {
    d.exec("ROLLBACK");
    throw e;
  }
}
