import { authed } from "@/server/http";
import { harvest } from "@/server/services/invest";

export const POST = authed((userId) => harvest(userId));
