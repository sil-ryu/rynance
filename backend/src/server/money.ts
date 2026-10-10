/** Split `total` minor units by integer percentages without losing a kuruş. */
export function percentOf(total: number, pct: number): number {
  return Math.floor((total * pct) / 100);
}

export function formatTry(minor: number): string {
  return new Intl.NumberFormat("tr-TR", { style: "currency", currency: "TRY" }).format(minor / 100);
}

export const MICRO = 1_000_000;
