# Rynance — architecture

Rynance is a personal finance app for an impulsive spender. Every salary is split automatically:
**50% locked in a vault, 20% invested, 30% left as the monthly allowance.** The app adds friction
exactly where impulse spending happens, and stays out of the way everywhere else.

```
┌────────────────────────┐   HTTPS / JSON (docs/API.md)   ┌──────────────────────────────┐
│ Android app (Kotlin)    │ ─────────────────────────────▶ │ Next.js 16 API (Node 24)      │
│ Jetpack Compose, MVVM   │   Bearer JWT                   │ src/app/api/v1/**/route.ts    │
│ Biometric gate          │                                │                               │
│ WorkManager sync (12h)  │                                │ services ─ domain (pure)      │
└────────────────────────┘                                │    │                          │
                                                          │ repos ── SQLite (node:sqlite) │
                                                          │    │                          │
                                                          │ providers                     │
                                                          │  ├ bank: mock | kuveytturk    │
                                                          │  └ market: synthetic prices   │
                                                          └──────────────────────────────┘
```

## Backend layout (`backend/src/server`)

| Layer | What lives there | Rule |
|---|---|---|
| `domain/` | Allocation split, vault unlock rules, settings policy, categoriser, insights, rebalancing strategy | **Pure functions, no I/O.** All business rules live here and are unit-tested. |
| `repos/` | SQL for users/settings, ledger, transactions | Only place that writes SQL (plus small queries in services). |
| `services/` | Orchestration: bank sync, vault, invest, dashboard, insights, settings | Opens transactions, calls domain + repos. |
| `providers/` | Bank adapters, market prices | Swap implementations without touching domain code. |
| `app/api/v1` | Route handlers | Thin: validate with zod, call a service, return JSON. |

### Money model: envelope ledger

There is one real bank account. Rynance tracks four **virtual envelopes** in an append-only
ledger (`ledger_entries`): `VAULT`, `INVEST_SHORT`, `INVEST_LONG`, `ALLOWANCE`. A balance is the
sum of its entries, so the history is always auditable and nothing is silently overwritten.

- Salary lands → `allocation_runs` row + four ledger entries (50/20/30, the invest slice split 30/70 short/long).
- Card spend → negative `ALLOWANCE` entry.
- Unlock released → `VAULT` → `ALLOWANCE` transfer.
- Paper trade → cash leaves `INVEST_*`, a `positions` row grows.

All money is **integer kuruş**; fund quantities are integer micro-units. No floats touch balances.

### Anti-impulse mechanics

| Mechanic | Where |
|---|---|
| Vault opens only for emergency (cooldown), New Year (Dec 31–Jan 7), or a trip planned ≥7 days ahead (≤30% of the vault) | `domain/vaultRules.ts` |
| Every unlock needs a written reason (≥10 chars). One request at a time. | `domain/vaultRules.ts` |
| Weakening a setting (lower savings, shorter cooldown, …) waits 7 days; strengthening is instant | `domain/settingsPolicy.ts` |
| Allowance can never drop below 10% (avoids rules so strict you abandon them) | `assertValidSplit` |
| Biometric confirmation for vault actions and settings | Android `BiometricPrompt` |
| Daily safe-spend number = allowance ÷ days to payday | `services/dashboard.ts` |

### Investing

`domain/strategy.ts` holds two model portfolios:

- **SHORT** (liquid, low volatility): money-market and short-term sukuk funds. "Harvest" sells only
  the gains and pays them into the allowance. This is the "quick money" side, but it comes from
  steady yield, not trading.
- **LONG** (growth): global equity, BIST 100 and gold funds, bought every payday and rebalanced
  when a position drifts more than 5 points from its target.

The broker is **paper trading** with synthetic prices (`providers/market.ts`). A real broker needs
an adapter with the same shape plus regulatory review. See ROADMAP.

### Insights ("the model", v1)

`domain/insights.ts` is a transparent heuristic model. Its signals are late-night buys, payday
splurges, many small buys, spike days, and food-delivery share. They produce a 0–100 impulse score,
per-transaction impulse flags, a month-end forecast and plain-language recommendations. When you
recategorise a transaction, a per-merchant rule is stored (`merchant_rules`) and applied
retroactively; this is the first learning loop. These signals are the feature set for the learned
model in the roadmap.

## Security notes

- Passwords: bcrypt (cost 12). Sessions: HS256 JWT, `JWT_SECRET` required in production.
- The IBAN is validated (mod-97) and only ever returned masked.
- Bank credentials column exists for OAuth tokens; encrypt at rest before storing real tokens.
- No secrets or personal data in source; use `.env.local` (git-ignored).
