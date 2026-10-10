import { z } from "zod";
import { UNLOCK_REASONS } from "@/server/domain/types";
import { authed, parseBody } from "@/server/http";
import { requestUnlock } from "@/server/services/vault";

const Body = z.object({
  reason: z.enum(UNLOCK_REASONS),
  amountMinor: z.int().positive(),
  note: z.string().max(500),
  tripStartDate: z.string().optional(),
});

export const POST = authed(async (userId, req) => ({ request: requestUnlock(userId, await parseBody(req, Body)) }), 201);
