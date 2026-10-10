import { authed } from "@/server/http";
import { unlinkAccount } from "@/server/services/bank";

export const DELETE = authed<{ id: string }>((userId, _req, { id }) => {
  unlinkAccount(userId, id);
  return { ok: true };
});
