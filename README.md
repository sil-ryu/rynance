# Rynance

A mobile-first (Android) finance app for an impulsive spender. Every salary splits itself:

| Share | Envelope | Behaviour |
|---|---|---|
| 50% | **Vault** | Locked. Opens only for an emergency (after a cooldown), at New Year (Dec 31–Jan 7), or for a trip planned ≥7 days ahead. |
| 20% | **Forge** (invest) | Auto-invested on payday: 30% short-term low-risk (gains harvested to the allowance), 70% long-term growth. Paper trading for now. |
| 30% | **Purse** (allowance) | Yours to spend, with a daily safe-spend number and impulse warnings. |

Design: zen × cyberpunk × medieval, dark only.

## Repo

```
android/   Kotlin + Jetpack Compose app        → android/README.md
backend/   Next.js 16 API + SQLite              → backend/README.md
docs/      API contract, architecture, banking, roadmap
```

## Quick start

1. **Backend:** `cd backend && npm install && npm run dev` (serves on http://localhost:3000).
2. **Android:** open `android/` in Android Studio and run on an emulator. The debug build talks
   to `http://10.0.2.2:3000/api/v1/`.
3. Register in the app, open **Codex → Bank**, link the **mock** bank with any valid TR IBAN,
   then hit **Sync**.

## Docs

- [docs/API.md](docs/API.md): REST contract (the source of truth for both sides)
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): design, money model, anti-impulse mechanics
- [docs/BANKING.md](docs/BANKING.md): the path to a real Kuveyt Türk connection
- [docs/ROADMAP.md](docs/ROADMAP.md): milestones, backlog, open product decisions
