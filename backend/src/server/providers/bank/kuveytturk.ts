import { env } from "../../env";
import { ApiError } from "../../errors";
import type { BankProvider, BankTransaction, LinkedAccount, SyncContext } from "./types";

/**
 * Kuveyt Türk adapter (skeleton).
 *
 * Kuveyt Türk exposes account APIs through its developer portal (OAuth 2.0). Access to real
 * customer accounts in Turkey runs under the open-banking rules (TCMB / ÖHVPS), which require
 * either a licensed account-information provider or an approved app with the customer's consent.
 *
 * To finish this adapter:
 *  1. Register an app on the Kuveyt Türk developer portal and obtain sandbox credentials.
 *  2. Set KT_API_BASE_URL, KT_CLIENT_ID, KT_CLIENT_SECRET in .env.local.
 *  3. Implement the consent/authorization-code flow and store the tokens in `bank_links.credentials`.
 *  4. Map the portal's account-transactions response to `BankTransaction` in `fetchTransactions`.
 *
 * Until then, link the `mock` provider to exercise the whole app end to end.
 */
export const kuveytTurkBank: BankProvider = {
  id: "kuveytturk",
  async fetchTransactions(account: LinkedAccount, ctx: SyncContext): Promise<BankTransaction[]> {
    const { baseUrl, clientId, clientSecret } = env().kuveytTurk;
    if (!baseUrl || !clientId || !clientSecret) {
      throw new ApiError(
        "CONFLICT",
        "Kuveyt Türk API is not configured on the server yet. Link the mock bank for now (see docs/BANKING.md).",
      );
    }
    if (!account.credentials) {
      throw new ApiError("CONFLICT", "This Kuveyt Türk link has no authorised consent yet.");
    }
    void ctx;
    throw new ApiError(
      "CONFLICT",
      "Kuveyt Türk transaction mapping is not implemented yet (see providers/bank/kuveytturk.ts).",
    );
  },
};
