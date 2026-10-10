export const BUCKETS = ["VAULT", "INVEST_SHORT", "INVEST_LONG", "ALLOWANCE"] as const;
export type Bucket = (typeof BUCKETS)[number];

export const UNLOCK_REASONS = ["EMERGENCY", "NEW_YEAR", "TRIP"] as const;
export type UnlockReason = (typeof UNLOCK_REASONS)[number];
export type UnlockStatus = "PENDING" | "RELEASED" | "CANCELLED";

export const SLEEVES = ["SHORT", "LONG"] as const;
export type Sleeve = (typeof SLEEVES)[number];

export const CATEGORIES = [
  "INCOME", "GROCERIES", "FOOD_DELIVERY", "DINING", "SHOPPING", "TRANSPORT", "BILLS", "RENT",
  "HEALTH", "ENTERTAINMENT", "GAMING", "SUBSCRIPTIONS", "TRAVEL", "TRANSFER", "EDUCATION", "OTHER",
] as const;
export type Category = (typeof CATEGORIES)[number];

/** Categories that are wants rather than needs — used by the impulse heuristics. */
export const DISCRETIONARY: ReadonlySet<Category> = new Set<Category>([
  "FOOD_DELIVERY", "DINING", "SHOPPING", "ENTERTAINMENT", "GAMING", "SUBSCRIPTIONS",
]);

export interface Settings {
  monthlyIncomeMinor: number;
  currency: string;
  savingsPct: number;
  investPct: number;
  investShortPct: number;
  paydayDay: number;
  emergencyCooldownHours: number;
  tripNoticeDays: number;
  tripMaxPct: number;
}

export const DEFAULT_SETTINGS: Omit<Settings, "monthlyIncomeMinor"> = {
  currency: "TRY",
  savingsPct: 50,
  investPct: 20,
  investShortPct: 30,
  paydayDay: 1,
  emergencyCooldownHours: 12,
  tripNoticeDays: 7,
  tripMaxPct: 30,
};

export interface Tx {
  id: string;
  bookedAt: string;
  amountMinor: number;
  description: string;
  merchant: string;
  category: Category;
}
