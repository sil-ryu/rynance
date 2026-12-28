import { beforeAll, describe, expect, it } from "vitest";
import { openDatabase, setDatabase } from "./db";

import * as register from "@/app/api/v1/auth/register/route";
import * as login from "@/app/api/v1/auth/login/route";
import * as meRoute from "@/app/api/v1/me/route";
import * as settingsRoute from "@/app/api/v1/settings/route";
import * as links from "@/app/api/v1/bank/links/route";
import * as sync from "@/app/api/v1/bank/sync/route";
import * as dashboardRoute from "@/app/api/v1/dashboard/route";
import * as txRoute from "@/app/api/v1/transactions/route";
import * as txItem from "@/app/api/v1/transactions/[id]/route";
import * as vaultRoute from "@/app/api/v1/vault/route";
import * as unlocks from "@/app/api/v1/vault/unlocks/route";
import * as release from "@/app/api/v1/vault/unlocks/[id]/release/route";
import * as cancel from "@/app/api/v1/vault/unlocks/[id]/cancel/route";
import * as invest from "@/app/api/v1/invest/route";
import * as harvest from "@/app/api/v1/invest/harvest/route";
import * as insights from "@/app/api/v1/insights/route";

type Handler = (req: Request, ctx: { params: Promise<Record<string, string>> }) => Promise<Response>;

let token = "";

async function call(h: unknown, method: string, body?: unknown, params: Record<string, string> = {}, query = "") {
  const req = new Request(`http://test/api/v1${query}`, {
    method,
    headers: { "content-type": "application/json", ...(token ? { authorization: `Bearer ${token}` } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const res = await (h as Handler)(req, { params: Promise.resolve(params) });
  return { status: res.status, json: await res.json() };
}

// The user's real Kuveyt Türk IBAN never appears in code; this is a checksum-valid test IBAN.
const TEST_IBAN = "TR33 0006 1005 1978 6457 8413 26";

beforeAll(() => setDatabase(openDatabase(":memory:")));

describe("Rynance API end to end", () => {
  it("registers and logs in", async () => {
    const r = await call(register.POST, "POST", {
      email: "ahmed@example.com", password: "correct horse", name: "Ahmed", occupation: "R&D", monthlyIncomeMinor: 2_250_000,
    });
    expect(r.status).toBe(201);
    token = "";
    const l = await call(login.POST, "POST", { email: "ahmed@example.com", password: "correct horse" });
    expect(l.status).toBe(200);
    token = l.json.token;

    const bad = await call(login.POST, "POST", { email: "ahmed@example.com", password: "nope" });
    expect(bad.json.error.code).toBe("UNAUTHORIZED");
  });

  it("rejects missing tokens", async () => {
    const saved = token;
    token = "";
    const r = await call(meRoute.GET, "GET");
    token = saved;
    expect(r.status).toBe(401);
    expect(r.json.error.code).toBe("UNAUTHORIZED");
  });

  it("validates IBANs and links the mock bank", async () => {
    const bad = await call(links.POST, "POST", { provider: "mock", iban: "TR00 0000 0000 0000 0000 0000 00" });
    expect(bad.status).toBe(400);
    const r = await call(links.POST, "POST", { provider: "mock", iban: TEST_IBAN });
    expect(r.status).toBe(201);
    expect(r.json.link.ibanMasked).toBe("TR33 **** **** **** **** 1326");
  });

  it("syncs, allocates salaries and auto-invests", async () => {
    const r = await call(sync.POST, "POST");
    expect(r.status).toBe(200);
    expect(r.json.imported).toBeGreaterThan(50);
    expect(r.json.allocations.length).toBeGreaterThanOrEqual(2);
    expect(r.json.allocations[0]).toMatchObject({ incomeMinor: 2_250_000, vaultMinor: 1_125_000, allowanceMinor: 675_000 });

    const again = await call(sync.POST, "POST");
    expect(again.json.imported).toBe(0); // idempotent

    const d = await call(dashboardRoute.GET, "GET");
    expect(d.json.balances.vaultMinor).toBe(1_125_000 * r.json.allocations.length);
    expect(d.json.recentTransactions.length).toBe(5);
    expect(d.json.impulseScore).toBeGreaterThanOrEqual(0);

    const p = await call(invest.GET, "GET");
    const long = p.json.sleeves.find((s: { sleeve: string }) => s.sleeve === "LONG");
    expect(long.cashMinor).toBeLessThan(10_000); // cash got invested
    expect(long.positions.some((x: { quantity: number }) => x.quantity > 0)).toBe(true);

    const h = await call(harvest.POST, "POST");
    expect(h.json.harvestedMinor).toBeGreaterThanOrEqual(0);
  });

  it("paginates transactions and learns categories", async () => {
    const page = await call(txRoute.GET, "GET", undefined, {}, "/transactions?limit=10");
    expect(page.json.items).toHaveLength(10);
    expect(page.json.nextBefore).toBeTruthy();
    const getir = (await call(txRoute.GET, "GET", undefined, {}, "/transactions?limit=200&category=GROCERIES")).json.items
      .find((t: { description: string }) => t.description.startsWith("GETIR"));
    expect(getir).toBeTruthy();
    const r = await call(txItem.PATCH, "PATCH", { category: "FOOD_DELIVERY" }, { id: getir.id });
    expect(r.json.transaction.category).toBe("FOOD_DELIVERY");
    const after = await call(txRoute.GET, "GET", undefined, {}, "/transactions?limit=200&category=GROCERIES");
    expect(after.json.items.some((t: { description: string }) => t.description.startsWith("GETIR"))).toBe(false);
  });

  it("enforces the vault lock", async () => {
    const v = await call(vaultRoute.GET, "GET");
    expect(v.json.balanceMinor).toBeGreaterThan(0);

    const tooVague = await call(unlocks.POST, "POST", { reason: "EMERGENCY", amountMinor: 100_000, note: "pls" });
    expect(tooVague.status).toBe(422);

    const ok = await call(unlocks.POST, "POST", { reason: "EMERGENCY", amountMinor: 100_000, note: "Laptop died, need it for work" });
    expect(ok.status).toBe(201);
    expect(ok.json.request.status).toBe("PENDING");

    const second = await call(unlocks.POST, "POST", { reason: "EMERGENCY", amountMinor: 100_000, note: "Another emergency here" });
    expect(second.status).toBe(422);

    const early = await call(release.POST, "POST", undefined, { id: ok.json.request.id });
    expect(early.status).toBe(422);
    expect(early.json.error.message).toMatch(/Still locked/);

    const c = await call(cancel.POST, "POST", undefined, { id: ok.json.request.id });
    expect(c.json.request.status).toBe("CANCELLED");
  });

  it("defers loosening settings by 7 days", async () => {
    const r = await call(settingsRoute.PATCH, "PATCH", { savingsPct: 40, emergencyCooldownHours: 24, name: "Ahmed K" });
    expect(r.status).toBe(200);
    expect(r.json.applied).toEqual(["emergencyCooldownHours"]);
    expect(r.json.deferred).toEqual(["savingsPct"]);
    expect(r.json.settings.savingsPct).toBe(50);
    expect(r.json.settings.allowancePct).toBe(30);
    expect(r.json.pendingChanges[0]).toMatchObject({ field: "savingsPct", fromValue: 50, toValue: 40 });

    const tooGreedy = await call(settingsRoute.PATCH, "PATCH", { savingsPct: 80, investPct: 20 });
    expect(tooGreedy.status).toBe(422);

    const unknown = await call(settingsRoute.PATCH, "PATCH", { hacker: 1 });
    expect(unknown.status).toBe(400);
  });

  it("keeps a Kuveyt Türk link inactive until the user consents", async () => {
    const r = await call(links.POST, "POST", { provider: "kuveytturk", iban: TEST_IBAN });
    expect(r.json.link.status).toBe("NEEDS_CONSENT");
    const s = await call(sync.POST, "POST");
    expect(s.status).toBe(409);
    expect(s.json.error.message).toMatch(/Connect your Kuveyt Türk account/);
    await call(links.POST, "POST", { provider: "mock", iban: TEST_IBAN }); // restore for later tests
  });

  it("produces insights", async () => {
    const r = await call(insights.GET, "GET");
    expect(r.status).toBe(200);
    expect(r.json.recommendations.length).toBeGreaterThan(0);
    expect(r.json).not.toHaveProperty("impulseTxIds");
    const bad = await call(insights.GET, "GET", undefined, {}, "/insights?month=2026-13");
    expect(bad.status).toBe(400);
  });
});
