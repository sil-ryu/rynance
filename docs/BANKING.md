# Connecting Kuveyt Türk

## Today

Link the **mock** provider (any valid TR IBAN works). It generates a deterministic 3-month history
of salary, bills and realistic spending, so every screen and rule can be exercised.

The `kuveytturk` provider is wired into the app (link, sync, error handling) but returns a clear
"not configured" error until the steps below are done.

## Path to the real account

1. **Developer access.** Register on the Kuveyt Türk developer portal and create an app to get
   sandbox client credentials. Read their account-information API docs for the consent flow and
   the transaction-list response format.
2. **Regulation.** In Turkey, third-party access to bank accounts falls under the Central Bank's
   open-banking framework (account information services, *hesap bilgisi hizmeti*). Production
   access for an app normally needs either a licensed provider in the middle or the bank's approval.
   For a personal project, ask the bank what they offer individuals. Many banks only allow sandbox
   access without a licence.
3. **Implement** `backend/src/server/providers/bank/kuveytturk.ts`:
   - OAuth authorization-code + consent flow → store tokens (encrypted) in `bank_links.credentials`.
   - Map transactions to `{ externalId, bookedAt, amountMinor, description }`.
4. **Real money movement (optional, later).** Today the vault is a *virtual* envelope. To lock
   funds physically, either open a separate Kuveyt Türk participation/savings account and move the
   vault share there on payday (payment-initiation API, or a standing order you set up in the bank
   app), or keep it virtual and rely on the app's friction. A standing order is the easiest real
   lock and needs no API at all.

## Fallbacks if API access isn't possible

- **Statement import:** Kuveyt Türk internet banking can export account activity. A CSV/Excel import
  endpoint feeding the same sync pipeline is a small addition (see ROADMAP).
- **Notification parsing:** the Android app could read the bank's push/SMS notifications (with
  permission) to capture spends in real time.
