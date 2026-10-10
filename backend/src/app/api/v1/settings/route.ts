import { z } from "zod";
import { authed, parseBody } from "@/server/http";
import { updateSettings } from "@/server/services/settings";

const pct = z.int().min(0).max(100);
const Body = z
  .object({
    monthlyIncomeMinor: z.int().min(0).max(1_000_000_000),
    savingsPct: pct,
    investPct: pct,
    investShortPct: pct,
    paydayDay: z.int().min(1).max(28),
    emergencyCooldownHours: z.int().min(0).max(168),
    tripNoticeDays: z.int().min(0).max(90),
    tripMaxPct: pct,
    name: z.string().trim().min(1).max(80),
    occupation: z.string().trim().max(80),
  })
  .partial()
  .strict();

export const PATCH = authed(async (userId, req) => updateSettings(userId, await parseBody(req, Body)));
