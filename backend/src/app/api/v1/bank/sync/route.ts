import { authed } from "@/server/http";
import { syncBank } from "@/server/services/bank";

export const POST = authed((userId) => syncBank(userId));
