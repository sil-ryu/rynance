# Connecting Kuveyt Türk

## Status

| | |
|---|---|
| ✅ | App registered on the Kuveyt Türk API Market (scopes `accounts offline_access`, own RSA key) |
| ✅ | Sandbox credentials verified: the token endpoint accepts the client, and the authorize URL reaches the bank login |
| ✅ | Connect flow: authorization code → token exchange → account pick → AES-GCM-sealed tokens on the link |
| ✅ | Signed API calls (`Signature` = base64 RSA-SHA256 of `accessToken + "?query"`), transaction import, token refresh |
| ⬜ | First end-to-end login with a sandbox test customer (confirms the debit sign and the response shape) |
| ⛔ | Production access to your real account (see "Eligibility") |

## How it works

1. Codex → Bank → link **Kuveyt Türk**. The link starts as `NEEDS_CONSENT`.
2. **Connect Kuveyt Türk** → `POST /bank/kuveytturk/connect` returns the bank login URL. Its `state`
   is a 15-minute signed token that names you.
3. You log in at the bank and approve. The bank redirects to `KT_REDIRECT_URI`
   (`/api/v1/bank/kuveytturk/callback`), and the backend exchanges the code, picks your TRY account
   and stores the tokens encrypted.
4. **Sync** pulls transactions in 30-day windows (`/v2/accounts/{suffix}/transactions`).
5. The access token lasts 1 hour and refreshes automatically. The refresh token lasts 24 hours.
   After that the link returns to `NEEDS_CONSENT` and the app shows **Reconnect**.

## Configuration (`backend/.env.local`)

| Variable | Value |
|---|---|
| `KT_IDENTITY_URL` | `https://prep-identity.kuveytturk.com.tr` (production: `https://identity.kuveytturk.com.tr`) |
| `KT_API_BASE_URL` | `https://prep-gateway.kuveytturk.com.tr` (production: `https://gateway.kuveytturk.com.tr`) |
| `KT_CLIENT_ID` / `KT_CLIENT_SECRET` | The portal's app "id" and client secret |
| `KT_API_KEY` | The portal's app "key" (not used by the documented flow; kept for reference) |
| `KT_PRIVATE_KEY_PATH` | `./secrets/kt_private.pem`. Its public half is uploaded to the portal |
| `KT_REDIRECT_URI` | Must **exactly** match the redirect URI registered on the portal |

The redirect URI must be reachable from the device whose browser does the login. `localhost` only
works when you log in from the PC's own browser. For a phone, register
`http://<PC LAN IP>:3000/api/v1/bank/kuveytturk/callback` (or an HTTPS tunnel URL) on the portal
and set the same value here.

## Sandbox test customers

From Kuveyt Türk's public FAQ: individual customer no. `97731540` or `41150`, password `121212`.
The OTP is any 6 digits (e.g. `123456`). These are fake bank customers with test data, not your account.

## Eligibility

Kuveyt Türk's FAQ says their API Market "is intended for corporate companies, business partners,
and developer teams. Our APIs are not available to individual users." Production also needs a
**Go Live** review (possibly a pentest) and IP whitelisting. Under Turkey's open-banking rules
(ÖHVPS), a consumer app reading customer accounts normally goes through a licensed provider.

Realistic routes to your real data:
- **Statement import** (CSV/XLSX export from internet banking) into the same sync pipeline. No approval needed.
- **Notification capture** on Android (read the bank's push/SMS with permission) for real-time spends.
- **Ask Kuveyt Türk** (acikbankacilik@kuveytturk.com.tr) or go through an employer or company as a business partner.

A **standing order** that moves 50% to a separate account on payday is still the easiest *real* lock
on the money itself, and needs no API.
