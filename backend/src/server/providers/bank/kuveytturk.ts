import { readFileSync } from "node:fs";
import { createHash, sign } from "node:crypto";
import { seal, unseal } from "../../crypto";
import { env } from "../../env";
import { ApiError } from "../../errors";
import type { BankProvider, BankTransaction, LinkedAccount, SyncContext } from "./types";

/**
 * Kuveyt Türk API Market adapter (authorization-code flow).
 *
 * Verified against the portal docs (developer.kuveytturk.com.tr):
 *  - Identity server: {KT_IDENTITY_URL}/connect/authorize | /connect/token, client_secret auth.
 *  - Every gateway call carries `Signature` = base64(RSA-SHA256(privateKey, accessToken + payload)),
 *    where payload is "?query" for GET and the raw JSON body for POST.
 *  - Access token lives 1h, refresh token 24h; after that the user must consent again.
 *  - Accounts: GET /v2/accounts. Transactions: GET /v2/accounts/{suffix}/transactions?beginDate&endDate&itemCount.
 *
 * Production access requires Kuveyt Türk's Go Live approval (and IP whitelisting); see docs/BANKING.md.
 */

const SCOPES = "accounts offline_access";
const ITEM_COUNT = 500;
const WINDOW_DAYS = 30;
const FIRST_SYNC_DAYS = 90;
const DAY_MS = 86_400_000;

export interface KtCredentials {
  accessToken: string;
  accessExpiresAt: number;
  refreshToken: string | null;
  suffix: number;
}

interface TokenResponse {
  access_token: string;
  expires_in: number;
  refresh_token?: string;
}

interface Envelope<T> {
  value: T;
  success: boolean;
  results?: { errorMessage?: string; errorCode?: string }[];
}

export interface KtAccount {
  suffix: number;
  iban: string;
  name: string;
  fxCode: string;
  balance: number;
  isActive: boolean;
}

interface KtActivity {
  suffix: number;
  date: string;
  description: string;
  amount: number;
  transactionReference: string;
  transactionId: string;
  transactionCode: string;
  seqNum: number;
  fxCode: string;
}

function config() {
  const c = env().kuveytTurk;
  if (!c.identityUrl || !c.baseUrl || !c.clientId || !c.clientSecret || !c.privateKeyPath || !c.redirectUri) {
    throw new ApiError("CONFLICT", "Kuveyt Türk API is not configured on the server (see docs/BANKING.md).");
  }
  return c as { [K in keyof typeof c]: string };
}

let cachedKey: { path: string; pem: string } | undefined;
function privateKey(path: string): string {
  if (cachedKey?.path !== path) cachedKey = { path, pem: readFileSync(path, "utf8") };
  return cachedKey.pem;
}

export function signPayload(accessToken: string, payload: string, keyPem: string): string {
  return sign("sha256", Buffer.from(accessToken + payload, "utf8"), keyPem).toString("base64");
}

export function authorizeUrl(state: string): string {
  const c = config();
  const q = new URLSearchParams({ response_type: "code", client_id: c.clientId, scope: SCOPES, redirect_uri: c.redirectUri, state, ui_locales: "tr" });
  return `${c.identityUrl}/connect/authorize?${q}`;
}

async function tokenRequest(form: Record<string, string>): Promise<TokenResponse> {
  const c = config();
  const res = await fetch(`${c.identityUrl}/connect/token`, {
    method: "POST",
    headers: {
      "content-type": "application/x-www-form-urlencoded",
      authorization: "Basic " + Buffer.from(`${c.clientId}:${c.clientSecret}`).toString("base64"),
    },
    body: new URLSearchParams(form),
  });
  const body = (await res.json().catch(() => ({}))) as TokenResponse & { error?: string };
  if (!res.ok || !body.access_token) {
    if (body.error === "invalid_grant") throw new ApiError("CONFLICT", "Kuveyt Türk session expired. Reconnect your bank in Codex.");
    throw new ApiError("CONFLICT", `Kuveyt Türk token request failed (${body.error ?? res.status}).`);
  }
  return body;
}

export async function exchangeCode(code: string): Promise<TokenResponse> {
  return tokenRequest({ grant_type: "authorization_code", code, redirect_uri: config().redirectUri });
}

async function signedGet<T>(path: string, params: Record<string, string>, accessToken: string): Promise<T> {
  const c = config();
  const qs = new URLSearchParams(params).toString();
  const query = qs ? `?${qs}` : "";
  const res = await fetch(`${c.baseUrl}${path}${query}`, {
    headers: {
      authorization: `Bearer ${accessToken}`,
      signature: signPayload(accessToken, query, privateKey(c.privateKeyPath)),
      "content-type": "application/json",
      languageid: "2",
    },
  });
  const body = (await res.json().catch(() => ({}))) as Envelope<T> & { message?: string };
  if (!res.ok || body.success === false) {
    const reason = body.results?.[0]?.errorMessage ?? body.message ?? `HTTP ${res.status}`;
    throw new ApiError("CONFLICT", `Kuveyt Türk API error: ${reason}`);
  }
  return body.value;
}

export async function listAccounts(accessToken: string): Promise<KtAccount[]> {
  const value = await signedGet<{ accountList: KtAccount[] }>("/v2/accounts", {}, accessToken);
  return value.accountList ?? [];
}

/** Prefer the account matching the linked IBAN, then the first active TRY account. */
export function pickAccount(accounts: KtAccount[], iban?: string): KtAccount | undefined {
  const norm = (s: string) => s.replace(/\s+/g, "").toUpperCase();
  return (
    (iban && accounts.find((a) => a.iban && norm(a.iban) === norm(iban))) ||
    accounts.find((a) => a.isActive && (a.fxCode === "TL" || a.fxCode === "TRY")) ||
    accounts[0]
  );
}

export function sealCredentials(c: KtCredentials): string {
  return seal(JSON.stringify(c));
}

const ymd = (t: number) => new Date(t + 3 * 3_600_000).toISOString().slice(0, 10); // Istanbul calendar date

/**
 * KT dates are local (Istanbul) without an offset, and often midnight-only. Midnight-only
 * timestamps are moved to noon so they don't trip the late-night impulse heuristic.
 */
export function toIso(ktDate: string): string {
  const local = /T00:00:00(\.0+)?$/.test(ktDate) ? ktDate.replace(/T00:00:00(\.0+)?$/, "T12:00:00") : ktDate;
  return new Date(`${local.slice(0, 19)}+03:00`).toISOString();
}

/** Stable id: the business key when present, else a hash of the row plus its occurrence index. */
export function mapActivities(rows: KtActivity[]): BankTransaction[] {
  const seen = new Map<string, number>();
  return rows.map((r) => {
    const base = r.transactionId
      ? `kt:${r.suffix}:${r.transactionId}`
      : `kt:${r.suffix}:` + createHash("sha256").update([r.date, r.amount, r.seqNum, r.transactionCode, r.description].join("|")).digest("hex").slice(0, 24);
    const n = seen.get(base) ?? 0;
    seen.set(base, n + 1);
    return {
      externalId: n ? `${base}#${n}` : base,
      bookedAt: toIso(r.date),
      amountMinor: Math.round(r.amount * 100),
      description: r.description.trim(),
    };
  });
}

async function fetchWindow(suffix: number, from: number, to: number, token: string): Promise<KtActivity[]> {
  const value = await signedGet<{ accountActivities: KtActivity[] }>(
    `/v2/accounts/${suffix}/transactions`,
    { beginDate: ymd(from), endDate: ymd(to), itemCount: String(ITEM_COUNT) },
    token,
  );
  const rows = value.accountActivities ?? [];
  // No paging in the API: if a window is full, split it.
  if (rows.length >= ITEM_COUNT && to - from > DAY_MS) {
    const mid = from + Math.floor((to - from) / 2 / DAY_MS) * DAY_MS;
    return [...(await fetchWindow(suffix, from, mid, token)), ...(await fetchWindow(suffix, mid + DAY_MS, to, token))];
  }
  return rows;
}

async function freshToken(creds: KtCredentials, ctx: SyncContext): Promise<KtCredentials> {
  if (creds.accessExpiresAt - 60_000 > ctx.now.getTime()) return creds;
  if (!creds.refreshToken) {
    ctx.saveCredentials(null);
    throw new ApiError("CONFLICT", "Kuveyt Türk session expired. Reconnect your bank in Codex.");
  }
  try {
    const t = await tokenRequest({ grant_type: "refresh_token", refresh_token: creds.refreshToken });
    const next: KtCredentials = {
      ...creds,
      accessToken: t.access_token,
      accessExpiresAt: ctx.now.getTime() + t.expires_in * 1000,
      refreshToken: t.refresh_token ?? creds.refreshToken,
    };
    ctx.saveCredentials(sealCredentials(next));
    return next;
  } catch (e) {
    ctx.saveCredentials(null);
    throw e;
  }
}

export const kuveytTurkBank: BankProvider = {
  id: "kuveytturk",
  async fetchTransactions(account: LinkedAccount, ctx: SyncContext): Promise<BankTransaction[]> {
    config();
    if (!account.credentials) {
      throw new ApiError("CONFLICT", "Connect your Kuveyt Türk account first (Codex → Bank → Connect).");
    }
    const creds = await freshToken(JSON.parse(unseal(account.credentials)) as KtCredentials, ctx);
    const end = ctx.now.getTime();
    // Re-read a few days of overlap: imports are idempotent and late postings get picked up.
    const start = ctx.since ? ctx.since.getTime() - 3 * DAY_MS : end - FIRST_SYNC_DAYS * DAY_MS;
    const rows: KtActivity[] = [];
    for (let from = start; from <= end; from += WINDOW_DAYS * DAY_MS) {
      rows.push(...(await fetchWindow(creds.suffix, from, Math.min(end, from + (WINDOW_DAYS - 1) * DAY_MS), creds.accessToken)));
    }
    return mapActivities(rows);
  },
};
