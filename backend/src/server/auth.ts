import bcrypt from "bcryptjs";
import { SignJWT, jwtVerify } from "jose";
import { env } from "./env";
import { ApiError } from "./errors";

export function hashPassword(password: string): Promise<string> {
  return bcrypt.hash(password, 12);
}

export function verifyPassword(password: string, hash: string): Promise<boolean> {
  return bcrypt.compare(password, hash);
}

export async function issueToken(userId: string): Promise<string> {
  const { jwtSecret, tokenTtl } = env();
  return new SignJWT({})
    .setProtectedHeader({ alg: "HS256" })
    .setSubject(userId)
    .setIssuedAt()
    .setExpirationTime(tokenTtl)
    .sign(jwtSecret);
}

/** Returns the authenticated user id or throws UNAUTHORIZED. */
export async function requireUser(req: Request): Promise<string> {
  const header = req.headers.get("authorization") ?? "";
  const token = header.startsWith("Bearer ") ? header.slice(7) : "";
  if (!token) throw new ApiError("UNAUTHORIZED", "Missing bearer token");
  try {
    const { payload } = await jwtVerify(token, env().jwtSecret, { algorithms: ["HS256"] });
    if (!payload.sub) throw new Error("no subject");
    return payload.sub;
  } catch {
    throw new ApiError("UNAUTHORIZED", "Invalid or expired token");
  }
}
