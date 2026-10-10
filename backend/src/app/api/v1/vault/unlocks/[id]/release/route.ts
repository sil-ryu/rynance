import { authed } from "@/server/http";
import { releaseUnlock } from "@/server/services/vault";

export const POST = authed<{ id: string }>((userId, _req, { id }) => ({ request: releaseUnlock(userId, id) }));
