import { z } from "zod";
import { hashPassword, issueToken } from "@/server/auth";
import { ApiError } from "@/server/errors";
import { handler, parseBody } from "@/server/http";
import { createUser, findUserByEmail } from "@/server/repos/users";

const Body = z.object({
  email: z.email(),
  password: z.string().min(8).max(200),
  name: z.string().trim().min(1).max(80),
  occupation: z.string().trim().max(80).optional(),
  monthlyIncomeMinor: z.int().min(0).max(1_000_000_000).optional(),
});

export const POST = handler(async (req) => {
  const body = await parseBody(req, Body);
  if (findUserByEmail(body.email)) throw new ApiError("CONFLICT", "An account with this email already exists");
  const user = createUser({
    ...body,
    passwordHash: await hashPassword(body.password),
    monthlyIncomeMinor: body.monthlyIncomeMinor ?? 0,
  });
  return { token: await issueToken(user.id), user };
}, 201);
