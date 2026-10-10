import { z } from "zod";
import { ApiError } from "./errors";
import { requireUser } from "./auth";
import { userExists } from "./repos/users";

type Ctx<P> = { params: Promise<P> };

function errorResponse(err: unknown): Response {
  if (err instanceof ApiError) {
    return Response.json({ error: { code: err.code, message: err.message } }, { status: err.status });
  }
  console.error(err);
  return Response.json({ error: { code: "INTERNAL", message: "Something went wrong" } }, { status: 500 });
}

/** Public handler: maps thrown ApiErrors to the error envelope. */
export function handler<P = Record<string, never>>(
  fn: (req: Request, params: P) => Promise<unknown> | unknown,
  status = 200,
) {
  return async (req: Request, ctx: Ctx<P>): Promise<Response> => {
    try {
      const body = await fn(req, await ctx.params);
      return body instanceof Response ? body : Response.json(body, { status });
    } catch (err) {
      return errorResponse(err);
    }
  };
}

/** Authenticated handler: resolves the bearer token to a user id first. */
export function authed<P = Record<string, never>>(
  fn: (userId: string, req: Request, params: P) => Promise<unknown> | unknown,
  status = 200,
) {
  return handler<P>(async (req, params) => {
    const userId = await requireUser(req);
    if (!userExists(userId)) throw new ApiError("UNAUTHORIZED", "Account no longer exists");
    return fn(userId, req, params);
  }, status);
}

export async function parseBody<S extends z.ZodType>(req: Request, schema: S): Promise<z.infer<S>> {
  let json: unknown;
  try {
    json = await req.json();
  } catch {
    throw new ApiError("VALIDATION", "Body must be valid JSON");
  }
  const result = schema.safeParse(json);
  if (!result.success) {
    const issue = result.error.issues[0];
    const path = issue.path.length ? `${issue.path.join(".")}: ` : "";
    throw new ApiError("VALIDATION", `${path}${issue.message}`);
  }
  return result.data;
}
