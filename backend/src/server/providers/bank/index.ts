import { kuveytTurkBank } from "./kuveytturk";
import { mockBank } from "./mock";
import type { BankProvider } from "./types";

export const BANK_PROVIDERS = ["mock", "kuveytturk"] as const;
export type BankProviderId = (typeof BANK_PROVIDERS)[number];

const registry: Record<BankProviderId, BankProvider> = {
  mock: mockBank,
  kuveytturk: kuveytTurkBank,
};

export function bankProvider(id: string): BankProvider {
  const p = registry[id as BankProviderId];
  if (!p) throw new Error(`Unknown bank provider ${id}`);
  return p;
}
