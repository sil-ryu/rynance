import { authed } from "@/server/http";
import { dashboard } from "@/server/services/dashboard";

export const GET = authed((userId) => dashboard(userId));
