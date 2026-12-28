import { SignJWT, jwtVerify } from "jose";
import { env } from "../env";
import { ApiError } from "../errors";
import { authorizeUrl, exchangeCode, listAccounts, pickAccount, sealCredentials } from "../providers/bank/kuveytturk";
import { currentLink, linkAccount, type BankLinkDto } from "./bank";

const STATE_PURPOSE = "kt-connect";

/** Step 1: a bank login URL whose `state` is a short-lived token naming the user. */
export async function startConnect(userId: string): Promise<{ authorizeUrl: string }> {
  const state = await new SignJWT({ purpose: STATE_PURPOSE })
    .setProtectedHeader({ alg: "HS256" })
    .setSubject(userId)
    .setIssuedAt()
    .setExpirationTime("15m")
    .sign(env().jwtSecret);
  return { authorizeUrl: authorizeUrl(state) };
}

/** Step 2 (bank redirects here): verify state, exchange the code, pick the account, store sealed tokens. */
export async function completeConnect(code: string, state: string, now: Date = new Date()): Promise<BankLinkDto> {
  let userId: string;
  try {
    const { payload } = await jwtVerify(state, env().jwtSecret, { algorithms: ["HS256"] });
    if (payload.purpose !== STATE_PURPOSE || !payload.sub) throw new Error("bad state");
    userId = payload.sub;
  } catch {
    throw new ApiError("UNAUTHORIZED", "This connect link expired. Start again from the app.");
  }

  const token = await exchangeCode(code);
  const account = pickAccount(await listAccounts(token.access_token), currentLink(userId)?.iban);
  if (!account) throw new ApiError("CONFLICT", "No accounts were returned for this Kuveyt Türk login.");

  const sealed = sealCredentials({
    accessToken: token.access_token,
    accessExpiresAt: now.getTime() + token.expires_in * 1000,
    refreshToken: token.refresh_token ?? null,
    suffix: account.suffix,
  });
  return linkAccount(userId, "kuveytturk", account.iban, sealed);
}
