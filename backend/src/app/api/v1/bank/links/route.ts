import { z } from "zod";
import { authed, parseBody } from "@/server/http";
import { BANK_PROVIDERS } from "@/server/providers/bank";
import { linkAccount, listLinks } from "@/server/services/bank";

const Body = z.object({ provider: z.enum(BANK_PROVIDERS), iban: z.string().min(26).max(40) });

export const GET = authed((userId) => ({ links: listLinks(userId) }));

export const POST = authed(async (userId, req) => {
  const { provider, iban } = await parseBody(req, Body);
  return { link: linkAccount(userId, provider, iban) };
}, 201);
