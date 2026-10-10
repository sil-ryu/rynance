import { authed } from "@/server/http";
import { listAllocations } from "@/server/services/bank";

export const GET = authed((userId) => ({ items: listAllocations(userId) }));
