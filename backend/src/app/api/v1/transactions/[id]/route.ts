import { z } from "zod";
import { notFound } from "@/server/errors";
import { authed, parseBody } from "@/server/http";
import { CATEGORIES } from "@/server/domain/types";
import { getTransaction, recategorize } from "@/server/repos/transactions";
import { withImpulseFlags } from "@/server/services/insights";

const Body = z.object({ category: z.enum(CATEGORIES) });

export const PATCH = authed<{ id: string }>(async (userId, req, { id }) => {
  const { category } = await parseBody(req, Body);
  const tx = getTransaction(userId, id);
  if (!tx) throw notFound("Transaction");
  const [transaction] = withImpulseFlags(userId, [recategorize(userId, tx, category)]);
  return { transaction };
});
