import { authed } from "@/server/http";
import { me } from "@/server/services/settings";

export const GET = authed((userId) => me(userId));
