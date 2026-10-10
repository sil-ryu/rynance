import { ApiError } from "@/server/errors";
import { authed } from "@/server/http";
import { monthOf } from "@/server/domain/insights";
import { monthInsights } from "@/server/services/insights";
import { isMonth } from "@/server/time";

export const GET = authed((userId, req) => {
  const month = new URL(req.url).searchParams.get("month") ?? monthOf(new Date());
  if (!isMonth(month)) throw new ApiError("VALIDATION", "month must be YYYY-MM");
  const { impulseTxIds, ...insights } = monthInsights(userId, month);
  void impulseTxIds;
  return insights;
});
