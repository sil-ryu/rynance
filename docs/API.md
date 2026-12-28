# Rynance API v1 — contract

Base URL: `http://<host>:3000/api/v1` (Android emulator: `http://10.0.2.2:3000/api/v1`).
All bodies are JSON. All endpoints except `/health`, `/auth/*` require `Authorization: Bearer <token>`.

## Conventions

- **Money is always integer minor units** (kuruş). Field names end in `Minor`. `22500.00 TRY` → `2250000`.
- Currency is a string on settings (`"TRY"`); amounts never carry currency individually.
- Timestamps are ISO-8601 UTC strings (`2026-10-09T18:00:00.000Z`). Dates without time are `YYYY-MM-DD`.
- Percentages are integers 0–100.
- Errors: non-2xx with body `{ "error": { "code": "STRING_CODE", "message": "Human readable" } }`.
  Codes: `UNAUTHORIZED` (401), `NOT_FOUND` (404), `VALIDATION` (400), `CONFLICT` (409), `RULE_VIOLATION` (422), `INTERNAL` (500).

### Enums

- `Bucket`: `VAULT` | `INVEST_SHORT` | `INVEST_LONG` | `ALLOWANCE`
- `UnlockReason`: `EMERGENCY` | `NEW_YEAR` | `TRIP`
- `UnlockStatus`: `PENDING` | `RELEASED` | `CANCELLED`
- `Sleeve`: `SHORT` | `LONG`
- `BankProvider`: `mock` | `kuveytturk`
- `BankLink.status`: `ACTIVE` | `NEEDS_CONSENT` (a real bank link that has no valid bank login yet; connect or reconnect)
- `Category`: `INCOME` | `GROCERIES` | `FOOD_DELIVERY` | `DINING` | `SHOPPING` | `TRANSPORT` | `BILLS` | `RENT` | `HEALTH` | `ENTERTAINMENT` | `GAMING` | `SUBSCRIPTIONS` | `TRAVEL` | `TRANSFER` | `EDUCATION` | `OTHER`

## Objects

```jsonc
// User
{ "id": "u_..", "email": "a@b.c", "name": "Ahmed", "occupation": "R&D", "createdAt": "..." }

// Settings
{
  "monthlyIncomeMinor": 2250000,
  "currency": "TRY",
  "savingsPct": 50,          // locked into the vault
  "investPct": 20,           // auto-invested
  "allowancePct": 30,        // derived: 100 - savings - invest (read-only)
  "investShortPct": 30,      // share of the invest slice going to the SHORT sleeve (rest LONG)
  "paydayDay": 1,            // 1..28
  "emergencyCooldownHours": 12,
  "tripNoticeDays": 7,
  "tripMaxPct": 30           // max % of vault releasable per trip
}

// PendingChange — loosening a protection is delayed 7 days (anti-impulse)
{ "id": "pc_..", "field": "savingsPct", "fromValue": 50, "toValue": 40, "effectiveAt": "...", "createdAt": "..." }

// Transaction
{ "id": "t_..", "bookedAt": "...", "amountMinor": -12999, "description": "TRENDYOL ISTANBUL",
  "merchant": "Trendyol", "category": "SHOPPING", "impulse": true }
// amountMinor < 0 is spending, > 0 is income. `impulse` = flagged by insights heuristics.

// AllocationRun
{ "id": "a_..", "transactionId": "t_..", "incomeMinor": 2250000, "vaultMinor": 1125000,
  "investShortMinor": 135000, "investLongMinor": 315000, "allowanceMinor": 675000, "createdAt": "..." }

// UnlockRequest
{ "id": "ur_..", "reason": "TRIP", "amountMinor": 500000, "note": "Trabzon trip",
  "tripStartDate": "2026-11-20", "status": "PENDING",
  "availableAt": "...", "createdAt": "...", "resolvedAt": null }

// BankLink
{ "id": "bl_..", "provider": "kuveytturk", "ibanMasked": "TR50 **** **** **** **** 0001",
  "status": "ACTIVE", "lastSyncAt": "..." }
```

## Endpoints

### Health & auth
| Method | Path | Body | Response |
|---|---|---|---|
| GET | `/health` | – | `{ "ok": true, "version": "0.1.0" }` |
| POST | `/auth/register` | `{ email, password (min 8), name, occupation?, monthlyIncomeMinor? }` | 201 `{ token, user }` (income defaults to 0 — set it in settings) |
| POST | `/auth/login` | `{ email, password }` | `{ token, user }` |

### Profile & settings
| Method | Path | Body | Response |
|---|---|---|---|
| GET | `/me` | – | `{ user, settings, pendingChanges: PendingChange[] }` |
| PATCH | `/settings` | any subset of writable Settings fields (+ `name`, `occupation`) | `{ settings, pendingChanges, applied: string[], deferred: string[] }` |
| DELETE | `/settings/pending/{id}` | – | `{ pendingChanges }` |

Rules: `savingsPct + investPct <= 90` (allowance ≥ 10%). Changes that **weaken** protection
(lower `savingsPct`, lower `investPct`, lower `emergencyCooldownHours`, lower `tripNoticeDays`,
higher `tripMaxPct`) are deferred 7 days and returned in `deferred`. Everything else applies immediately.

### Dashboard
`GET /dashboard` →
```jsonc
{
  "balances": { "vaultMinor": 0, "investShortMinor": 0, "investLongMinor": 0, "allowanceMinor": 0, "netWorthMinor": 0 },
  "month": {
    "label": "2026-10",
    "incomeMinor": 0, "spentMinor": 0,
    "allowanceBudgetMinor": 0,     // this month's allowance allocation
    "dailySafeSpendMinor": 0,      // allowance balance / days until next payday
    "daysUntilPayday": 0
  },
  "impulseScore": 0,               // 0 (calm) .. 100 (very impulsive)
  "activeUnlock": null,            // UnlockRequest | null
  "recentTransactions": []         // Transaction[] (max 5)
}
```

### Bank
| Method | Path | Body | Response |
|---|---|---|---|
| GET | `/bank/links` | – | `{ links: BankLink[] }` |
| POST | `/bank/links` | `{ provider, iban }` | 201 `{ link }` (one active link per user; replaces existing) |
| DELETE | `/bank/links/{id}` | – | `{ ok: true }` |
| POST | `/bank/sync` | – | `{ imported: number, allocations: AllocationRun[] }` (409 when the link needs consent) |
| POST | `/bank/kuveytturk/connect` | – | `{ authorizeUrl }`: open it in a browser to log in at the bank and approve |
| GET | `/bank/kuveytturk/callback?code&state` | – | Bank redirect target (public). Returns an HTML page and stores sealed tokens on the link |

### Transactions & allocations
| Method | Path | Body | Response |
|---|---|---|---|
| GET | `/transactions?limit=50&before=<ISO>&category=<Category>` | – | `{ items: Transaction[], nextBefore: string\|null }` |
| PATCH | `/transactions/{id}` | `{ category }` | `{ transaction }` (also teaches the merchant rule) |
| GET | `/allocations` | – | `{ items: AllocationRun[] }` |
| POST | `/allocations/preview` | `{ incomeMinor }` | `{ vaultMinor, investShortMinor, investLongMinor, allowanceMinor }` |

### Vault
`GET /vault` →
```jsonc
{
  "balanceMinor": 0,
  "requests": [],                     // UnlockRequest[] newest first
  "rules": {
    "emergencyCooldownHours": 12,
    "tripNoticeDays": 7,
    "tripMaxPct": 30,
    "newYearWindow": { "start": "12-31", "end": "01-07" },
    "newYearOpenNow": false
  }
}
```
| Method | Path | Body | Response |
|---|---|---|---|
| POST | `/vault/unlocks` | `{ reason, amountMinor, note, tripStartDate? }` | 201 `{ request }` or 422 `RULE_VIOLATION` |
| POST | `/vault/unlocks/{id}/release` | – | `{ request }` (422 if `availableAt` is in the future) |
| POST | `/vault/unlocks/{id}/cancel` | – | `{ request }` |

Rules: one PENDING request at a time; `note` ≥ 10 chars; amount ≤ vault balance.
`EMERGENCY` → available after cooldown. `NEW_YEAR` → only inside the window, available immediately.
`TRIP` → `tripStartDate` ≥ today + `tripNoticeDays`, amount ≤ `tripMaxPct`% of vault, available 2 days before the trip.
Released funds move from `VAULT` to `ALLOWANCE`.

### Invest (paper-trading broker by default)
`GET /invest` →
```jsonc
{
  "mode": "paper",
  "sleeves": [{
    "sleeve": "LONG",
    "cashMinor": 0, "valueMinor": 0, "costMinor": 0, "pnlMinor": 0, "pnlPct": 0.0,
    "positions": [{ "symbol": "GLOBAL-EQ", "name": "Global equity index", "quantity": 1.234,
                    "priceMinor": 0, "valueMinor": 0, "costMinor": 0, "targetWeight": 50, "weight": 48.2 }]
  }],
  "lastRebalanceAt": null
}
```
| Method | Path | Body | Response |
|---|---|---|---|
| POST | `/invest/rebalance` | – | `{ trades: [{ sleeve, symbol, side: "BUY"\|"SELL", quantity, priceMinor, amountMinor }] }` |
| POST | `/invest/harvest` | – | `{ harvestedMinor }` (SHORT sleeve gains above cost → ALLOWANCE) |

### Insights
`GET /insights?month=YYYY-MM` →
```jsonc
{
  "month": "2026-10",
  "spentMinor": 0,
  "byCategory": [{ "category": "SHOPPING", "spentMinor": 0, "pct": 23.5, "count": 4 }],
  "impulse": { "score": 42, "signals": [{ "key": "late_night", "label": "Late-night purchases", "detail": "6 purchases after 22:00", "weight": 15 }] },
  "forecast": { "projectedSpendMinor": 0, "allowanceBudgetMinor": 0, "onTrack": true },
  "recommendations": ["..."]
}
```
