# Rynance backend

Next.js 16 route handlers on Node 24, SQLite via the built-in `node:sqlite` (no native modules, no ORM).

## Run

```bash
npm install
cp .env.example .env.local     # optional in dev; JWT_SECRET is required in production
npm run dev                    # http://localhost:3000/api/v1/health
```

The database file (`./data/rynance.db`) and its schema are created on first request.

## Try it

```bash
B=http://localhost:3000/api/v1
TOKEN=$(curl -s -X POST $B/auth/register -H 'content-type: application/json' \
  -d '{"email":"me@example.com","password":"password123","name":"Ahmed","occupation":"R&D","monthlyIncomeMinor":2250000}' \
  | node -pe 'JSON.parse(require("fs").readFileSync(0)).token')
curl -s -X POST $B/bank/links -H "Authorization: Bearer $TOKEN" -H 'content-type: application/json' \
  -d '{"provider":"mock","iban":"TR330006100519786457841326"}'
curl -s -X POST $B/bank/sync -H "Authorization: Bearer $TOKEN"
curl -s $B/dashboard -H "Authorization: Bearer $TOKEN"
```

## Scripts

| Script | Does |
|---|---|
| `npm run dev` | Dev server with hot reload |
| `npm test` | Vitest: domain rules + end-to-end API flow on an in-memory DB |
| `npm run typecheck` / `npm run lint` | TypeScript / ESLint |
| `npm run build` | Production build (`output: standalone`, used by the Dockerfile) |

## Docker

From the repo root: put `JWT_SECRET=...` in `.env`, then run `docker compose up --build`. Data
persists in the `rynance-data` volume.

See `../docs/ARCHITECTURE.md` for the design and `../docs/API.md` for the contract.
