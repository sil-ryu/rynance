import { notFound } from "@/server/errors";
import { authed } from "@/server/http";
import { deletePendingChange, listPendingChanges } from "@/server/repos/users";

export const DELETE = authed<{ id: string }>((userId, _req, { id }) => {
  if (!deletePendingChange(userId, id)) throw notFound("Pending change");
  return { pendingChanges: listPendingChanges(userId) };
});
