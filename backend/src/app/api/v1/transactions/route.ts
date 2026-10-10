import { ApiError } from "@/server/errors";
import { authed } from "@/server/http";
import { CATEGORIES, type Category } from "@/server/domain/types";
import { listTransactions } from "@/server/repos/transactions";
import { withImpulseFlags } from "@/server/services/insights";

export const GET = authed((userId, req) => {
  const q = new URL(req.url).searchParams;
  const limit = Math.min(200, Math.max(1, Number(q.get("limit") ?? 50) || 50));
  const before = q.get("before") ?? undefined;
  if (before && Number.isNaN(Date.parse(before))) throw new ApiError("VALIDATION", "before must be an ISO timestamp");
  const category = q.get("category") ?? undefined;
  if (category && !CATEGORIES.includes(category as Category)) throw new ApiError("VALIDATION", "Unknown category");

  const items = listTransactions(userId, { limit, before, category: category as Category | undefined });
  return {
    items: withImpulseFlags(userId, items),
    nextBefore: items.length === limit ? items[items.length - 1].bookedAt : null,
  };
});
