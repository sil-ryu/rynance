export interface BankTransaction {
  /** Stable id from the bank — sync is idempotent on it. */
  externalId: string;
  bookedAt: string;
  /** Negative = money out, positive = money in. Minor units. */
  amountMinor: number;
  description: string;
}

export interface LinkedAccount {
  id: string;
  iban: string;
  credentials: string | null;
}

export interface SyncContext {
  now: Date;
  since: Date | null;
  monthlyIncomeMinor: number;
  paydayDay: number;
  /** Persist refreshed provider credentials (already sealed), or null when consent is gone. */
  saveCredentials: (sealed: string | null) => void;
}

export interface BankProvider {
  readonly id: "mock" | "kuveytturk";
  fetchTransactions(account: LinkedAccount, ctx: SyncContext): Promise<BankTransaction[]>;
}
