import { z } from "zod";
import { issueToken, verifyPassword } from "@/server/auth";
import { ApiError } from "@/server/errors";
import { handler, parseBody } from "@/server/http";
import { findUserByEmail } from "@/server/repos/users";

const Body = z.object({ email: z.email(), password: z.string().min(1) });

export const POST = handler(async (req) => {
  const { email, password } = await parseBody(req, Body);
  const found = findUserByEmail(email);
  if (!found || !(await verifyPassword(password, found.passwordHash))) {
    throw new ApiError("UNAUTHORIZED", "Email or password is incorrect");
  }
  const { passwordHash, ...user } = found;
  void passwordHash;
  return { token: await issueToken(user.id), user };
});
