import { authed } from "@/server/http";
import { startConnect } from "@/server/services/kuveytturkConnect";

export const POST = authed((userId) => startConnect(userId));
