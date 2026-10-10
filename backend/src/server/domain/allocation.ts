import { percentOf } from "../money";
import type { Settings } from "./types";

export interface Split {
  vaultMinor: number;
  investShortMinor: number;
  investLongMinor: number;
  allowanceMinor: number;
}

/**
 * Split an income into the four envelopes. Rounding remainders go to the allowance,
 * so the parts always sum exactly to the income.
 */
export function splitIncome(
  incomeMinor: number,
  s: Pick<Settings, "savingsPct" | "investPct" | "investShortPct">,
): Split {
  const vaultMinor = percentOf(incomeMinor, s.savingsPct);
  const investMinor = percentOf(incomeMinor, s.investPct);
  const investShortMinor = percentOf(investMinor, s.investShortPct);
  const investLongMinor = investMinor - investShortMinor;
  const allowanceMinor = incomeMinor - vaultMinor - investMinor;
  return { vaultMinor, investShortMinor, investLongMinor, allowanceMinor };
}
