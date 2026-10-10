# Rynance — roadmap & project plan

Status key: ✅ done · 🟡 in progress / partial · ⬜ not started

## Milestone 1 — Foundation (this build)

| | Item |
|---|---|
| ✅ | API contract (`docs/API.md`) |
| ✅ | Next.js 16 backend: auth, settings, envelope ledger, allocation engine |
| ✅ | Vault lock rules (emergency cooldown, New Year window, trip notice + cap) |
| ✅ | 7-day delay on loosening settings |
| ✅ | Mock bank (deterministic Kuveyt Türk-like history), sync, idempotent import |
| ✅ | Paper-trading SHORT/LONG sleeves, auto-invest on payday, rebalance, gain harvest |
| ✅ | Insights v1: categoriser (Turkish merchants), impulse score, forecast, recommendations |
| ✅ | Learned merchant categories from user corrections |
| ✅ | Backend tests (domain + end-to-end API), Dockerfile, compose |
| 🟡 | Android app (Compose): all 7 screens, biometric gate, background sync (needs first device build) |

## Milestone 2 — Real data

| | Item | Notes |
|---|---|---|
| ⬜ | Kuveyt Türk sandbox integration | See `docs/BANKING.md` |
| ⬜ | Statement (CSV/XLSX) import | Fallback if API access is blocked |
| ⬜ | Encrypt bank tokens at rest | AES-GCM with a key from env/KMS |
| ⬜ | Standing-order guide for a physical savings lock | No API needed |
| ⬜ | Refresh tokens + device sessions; login rate limiting | |

## Milestone 3 — Smarter money

| | Item | Notes |
|---|---|---|
| ⬜ | Learned spending model | Train per-user on v1 signals + time/merchant/amount features to predict impulse purchases and month-end balance. Start with gradient-boosted trees or logistic regression; ship only if it beats the heuristic on held-out months. |
| ⬜ | LLM financial coach | Monthly narrative review + plan, using insights JSON as context (Claude API). Keep numbers computed by code, not the model. |
| ⬜ | Real-time nudges | Push when a purchase is flagged impulse, or when daily safe-spend drops below a threshold |
| ⬜ | Goals | Trip / emergency-fund targets with progress |
| ⬜ | Real broker adapter | Needs a licensed Turkish brokerage API; keep paper mode as default |

## Milestone 4 — Polish & release

| | Item |
|---|---|
| ⬜ | Home-screen widget: daily safe-spend |
| ⬜ | Postgres option for hosted deployment |
| ⬜ | Play Store internal testing track, crash reporting |
| ⬜ | Backup/export of all personal data |

## Product decisions to revisit

1. **Allowance size.** Settled: there's no rent or food to pay, so the 30% (₺6,750) is all
   discretionary except the monthly metrobus pass. If spending stays well under budget for a few
   months, consider raising `savingsPct`. Tightening applies instantly.
2. **"Quick money" expectations.** Short-term stock trading doesn't reliably produce quick money and
   is the riskiest thing an impulsive personality can automate. The SHORT sleeve is deliberately
   low-risk yield whose gains are harvested to the allowance.
3. **Emergency cooldown length.** 12h default. Shorter is safer for real emergencies; longer stops
   more impulses. Tune after a few months of data.
