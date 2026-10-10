import { z } from "zod";
import { splitIncome } from "@/server/domain/allocation";
import { authed, parseBody } from "@/server/http";
import { getSettings } from "@/server/repos/users";

const Body = z.object({ incomeMinor: z.int().min(0).max(1_000_000_000) });

export const POST = authed(async (userId, req) => {
  const { incomeMinor } = await parseBody(req, Body);
  return splitIncome(incomeMinor, getSettings(userId));
});
