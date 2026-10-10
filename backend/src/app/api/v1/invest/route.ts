import { authed } from "@/server/http";
import { portfolio } from "@/server/services/invest";

export const GET = authed((userId) => portfolio(userId));
