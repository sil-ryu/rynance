import { authed } from "@/server/http";
import { getVault } from "@/server/services/vault";

export const GET = authed((userId) => getVault(userId));
