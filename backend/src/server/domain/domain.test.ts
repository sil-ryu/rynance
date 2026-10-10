import { describe, expect, it } from "vitest";
import { ApiError } from "../errors";
import { splitIncome } from "./allocation";
import { categorize, merchantKey } from "./categorize";
import { analyzeMonth } from "./insights";
import { assertValidSplit, isLoosening, planSettingsChange } from "./settingsPolicy";
import { planRebalance } from "./strategy";
import { DEFAULT_SETTINGS, type Settings, type Tx } from "./types";
import { evaluateUnlock, isNewYearWindow } from "./vaultRules";

const settings: Settings = { ...DEFAULT_SETTINGS, monthlyIncomeMinor: 2_250_000 };

describe("splitIncome", () => {
  it("splits 22,500 TRY into 50/20/30 with a 30/70 short/long invest split", () => {
    expect(splitIncome(2_250_000, settings)).toEqual({
      vaultMinor: 1_125_000,
      investShortMinor: 135_000,
      investLongMinor: 315_000,
      allowanceMinor: 675_000,
    });
  });

  it("never loses a kuruş to rounding", () => {
    const s = splitIncome(1_234_567, { savingsPct: 33, investPct: 17, investShortPct: 41 });
    expect(s.vaultMinor + s.investShortMinor + s.investLongMinor + s.allowanceMinor).toBe(1_234_567);
  });
});

describe("settings policy", () => {
  it("defers loosening changes and applies tightening ones", () => {
    const plan = planSettingsChange(settings, { savingsPct: 40, emergencyCooldownHours: 24, tripMaxPct: 50, monthlyIncomeMinor: 3_000_000 });
    expect(plan.immediate).toEqual({ emergencyCooldownHours: 24, monthlyIncomeMinor: 3_000_000 });
    expect(plan.deferred.map((d) => d.field).sort()).toEqual(["savingsPct", "tripMaxPct"]);
  });

  it("knows the direction of each protection", () => {
    expect(isLoosening("savingsPct", 50, 60)).toBe(false);
    expect(isLoosening("tripMaxPct", 30, 20)).toBe(false);
    expect(isLoosening("tripNoticeDays", 7, 3)).toBe(true);
    expect(isLoosening("paydayDay", 1, 15)).toBe(false);
  });

  it("requires at least 10% allowance", () => {
    expect(() => assertValidSplit({ savingsPct: 70, investPct: 25 })).toThrow(ApiError);
    expect(() => assertValidSplit({ savingsPct: 70, investPct: 20 })).not.toThrow();
  });
});

describe("vault rules", () => {
  const ctx = {
    now: new Date("2026-10-09T12:00:00Z"),
    vaultBalanceMinor: 3_000_000,
    hasPendingRequest: false,
    settings,
  };

  it("delays emergencies by the cooldown", () => {
    const { availableAt } = evaluateUnlock({ reason: "EMERGENCY", amountMinor: 100_000, note: "Dentist emergency surgery" }, ctx);
    expect(availableAt.toISOString()).toBe("2026-10-10T00:00:00.000Z");
  });

  it("only opens New Year access in the window (Istanbul time)", () => {
    const req = { reason: "NEW_YEAR" as const, amountMinor: 100_000, note: "New year celebration" };
    expect(() => evaluateUnlock(req, ctx)).toThrow(/New Year window/);
    // 21:30 UTC on Dec 30 is already Dec 31 00:30 in Istanbul.
    expect(isNewYearWindow(new Date("2026-12-30T21:30:00Z"))).toBe(true);
    expect(isNewYearWindow(new Date("2027-01-07T20:59:00Z"))).toBe(true);
    expect(isNewYearWindow(new Date("2027-01-07T21:00:00Z"))).toBe(false);
  });

  it("requires trip notice and caps the amount", () => {
    const trip = { reason: "TRIP" as const, note: "Trabzon with friends", amountMinor: 500_000 };
    expect(() => evaluateUnlock({ ...trip, tripStartDate: "2026-10-12" }, ctx)).toThrow(/7 days ahead/);
    expect(() => evaluateUnlock({ ...trip, tripStartDate: "2026-11-01", amountMinor: 1_000_000 }, ctx)).toThrow(/30%/);
    const { availableAt } = evaluateUnlock({ ...trip, tripStartDate: "2026-11-01" }, ctx);
    expect(availableAt.toISOString()).toBe("2026-10-30T00:00:00.000Z");
  });

  it("rejects short notes, overdrafts and parallel requests", () => {
    const base = { reason: "EMERGENCY" as const, amountMinor: 100_000, note: "Car broke down on highway" };
    expect(() => evaluateUnlock({ ...base, note: "want it" }, ctx)).toThrow(/at least 10/);
    expect(() => evaluateUnlock({ ...base, amountMinor: 9_999_999 }, ctx)).toThrow(/exceeds/);
    expect(() => evaluateUnlock(base, { ...ctx, hasPendingRequest: true })).toThrow(/pending/);
  });
});

describe("categorize", () => {
  it("uses Turkish merchant keywords", () => {
    expect(categorize("YEMEKSEPETI*BURGER", -25_000).category).toBe("FOOD_DELIVERY");
    expect(categorize("GETIR ISTANBUL", -10_000).category).toBe("GROCERIES");
    expect(categorize("TRENDYOL.COM ISTANBUL", -99_000).category).toBe("SHOPPING");
    expect(categorize("MAAS ODEMESI AR-GE", 2_250_000).category).toBe("INCOME");
  });

  it("keeps brand names with digits and drops noise in merchant keys", () => {
    expect(merchantKey("A101 KADIKOY")).toBe("A101 KADIKOY");
    expect(merchantKey("TRENDYOL.COM ISTANBUL")).toBe("TRENDYOL ISTANBUL");
    expect(merchantKey("POS 4411 MIGROS 0032")).toBe("MIGROS");
    expect(categorize("A101 KADIKOY", -5_000).merchant).toBe("A101 Kadikoy");
  });

  it("prefers what the user taught it", () => {
    const learned = new Map([[merchantKey("GETIR ISTANBUL"), "FOOD_DELIVERY" as const]]);
    expect(categorize("GETIR ISTANBUL", -10_000, learned).category).toBe("FOOD_DELIVERY");
  });
});

describe("analyzeMonth", () => {
  const mk = (id: string, bookedAt: string, amountMinor: number, category: Tx["category"]): Tx => ({
    id, bookedAt, amountMinor, category, description: id, merchant: id,
  });

  it("flags late-night and payday splurges", () => {
    const txs = [
      mk("salary", "2026-10-01T06:00:00Z", 2_250_000, "INCOME"),
      mk("late", "2026-10-01T20:30:00Z", -150_000, "SHOPPING"), // 23:30 Istanbul
      mk("splurge", "2026-10-02T10:00:00Z", -200_000, "SHOPPING"),
      mk("groceries", "2026-10-05T10:00:00Z", -50_000, "GROCERIES"),
    ];
    const r = analyzeMonth(txs, "2026-10", 675_000, new Date("2026-10-31T12:00:00Z"));
    expect(r.spentMinor).toBe(400_000);
    expect(r.impulse.signals.map((s) => s.key)).toEqual(expect.arrayContaining(["late_night", "payday_splurge"]));
    expect(r.impulseTxIds.has("late")).toBe(true);
    expect(r.impulseTxIds.has("groceries")).toBe(false);
    expect(r.byCategory[0]).toMatchObject({ category: "SHOPPING", spentMinor: 350_000 });
  });

  it("projects month-end spend from the current pace", () => {
    const txs = [mk("a", "2026-10-05T10:00:00Z", -100_000, "GROCERIES")];
    const r = analyzeMonth(txs, "2026-10", 200_000, new Date("2026-10-10T12:00:00Z"));
    expect(r.forecast.projectedSpendMinor).toBe(310_000);
    expect(r.forecast.onTrack).toBe(false);
  });

  it("counts a monthly transit pass once instead of extrapolating it", () => {
    const pass = { ...mk("pass", "2026-10-02T07:00:00Z", -150_000, "TRANSPORT"), description: "ISTANBULKART ABONMAN METROBUS" };
    const r = analyzeMonth([pass], "2026-10", 675_000, new Date("2026-10-10T12:00:00Z"));
    expect(r.forecast.projectedSpendMinor).toBe(150_000);
  });
});

describe("planRebalance", () => {
  const prices = { "GLOBAL-EQ": 50_000, "TR-EQ": 10_000, GOLD: 400_000 };

  it("invests all cash toward target weights", () => {
    const trades = planRebalance("LONG", 1_000_000, [], prices);
    expect(trades.every((t) => t.side === "BUY")).toBe(true);
    const spent = trades.reduce((a, t) => a + t.amountMinor, 0);
    expect(spent).toBeLessThanOrEqual(1_000_000);
    expect(spent).toBeGreaterThan(990_000);
    const global = trades.find((t) => t.symbol === "GLOBAL-EQ")!;
    expect(global.amountMinor).toBeCloseTo(500_000, -2);
  });

  it("trims a position that drifted far above target", () => {
    const trades = planRebalance("LONG", 0, [{ symbol: "GOLD", quantityMicro: 2_500_000 }], prices);
    expect(trades.find((t) => t.symbol === "GOLD")?.side).toBe("SELL");
  });
});
