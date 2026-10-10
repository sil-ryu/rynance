export interface Env {
  databasePath: string;
  jwtSecret: Uint8Array;
  tokenTtl: string;
  kuveytTurk: {
    baseUrl: string | undefined;
    clientId: string | undefined;
    clientSecret: string | undefined;
  };
}

let cached: Env | undefined;

export function env(): Env {
  if (cached) return cached;
  const secret = process.env.JWT_SECRET;
  if (!secret && process.env.NODE_ENV === "production") {
    throw new Error("JWT_SECRET must be set in production");
  }
  cached = {
    databasePath: process.env.DATABASE_PATH ?? "./data/rynance.db",
    jwtSecret: new TextEncoder().encode(secret ?? "dev-only-insecure-secret-change-me"),
    tokenTtl: process.env.TOKEN_TTL ?? "30d",
    kuveytTurk: {
      baseUrl: process.env.KT_API_BASE_URL,
      clientId: process.env.KT_CLIENT_ID,
      clientSecret: process.env.KT_CLIENT_SECRET,
    },
  };
  return cached;
}
