import { monthOf } from "../domain/insights";
import { balances } from "../repos/ledger";
import { listTransactions, transactionsBetween } from "../repos/transactions";
import { getSettings } from "../repos/users";
import { daysUntilPayday, monthRange } from "../time";
import { allowanceBudget, monthInsights, withImpulseFlags } from "./insights";
import { sleeveValueMinor } from "./invest";
import { activeUnlock } from "./vault";

export function dashboard(userId: string, now: Date = new Date()) {
  const s = getSettings(userId, now);
  const b = balances(userId);
  const investShortMinor = sleeveValueMinor(userId, "SHORT", now);
  const investLongMinor = sleeveValueMinor(userId, "LONG", now);

  const month = monthOf(now);
  const insights = monthInsights(userId, month, now);
  const days = daysUntilPayday(now, s.paydayDay);
  const incomeMinor = monthIncome(userId, month);

  return {
    balances: {
      vaultMinor: b.VAULT,
      investShortMinor,
      investLongMinor,
      allowanceMinor: b.ALLOWANCE,
      netWorthMinor: b.VAULT + investShortMinor + investLongMinor + b.ALLOWANCE,
    },
    month: {
      label: month,
      incomeMinor,
      spentMinor: insights.spentMinor,
      allowanceBudgetMinor: allowanceBudget(userId, month),
      dailySafeSpendMinor: Math.max(0, Math.floor(b.ALLOWANCE / Math.max(1, days))),
      daysUntilPayday: days,
    },
    impulseScore: insights.impulse.score,
    activeUnlock: activeUnlock(userId),
    recentTransactions: withImpulseFlags(userId, listTransactions(userId, { limit: 5 }), now),
  };
}

function monthIncome(userId: string, month: string): number {
  const [from, to] = monthRange(month);
  return transactionsBetween(userId, from, to).filter((t) => t.amountMinor > 0).reduce((a, t) => a + t.amountMinor, 0);
}
