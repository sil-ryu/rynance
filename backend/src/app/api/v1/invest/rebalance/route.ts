import { authed } from "@/server/http";
import { rebalance } from "@/server/services/invest";

export const POST = authed((userId) => rebalance(userId));
