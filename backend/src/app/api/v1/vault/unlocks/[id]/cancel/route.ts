import { authed } from "@/server/http";
import { cancelUnlock } from "@/server/services/vault";

export const POST = authed<{ id: string }>((userId, _req, { id }) => ({ request: cancelUnlock(userId, id) }));
