export interface Env {
  databasePath: string;
  jwtSecret: Uint8Array;
  tokenTtl: string;
  kuveytTurk: {
    identityUrl: string | undefined;
    baseUrl: string | undefined;
    clientId: string | undefined;
    clientSecret: string | undefined;
    privateKeyPath: string | undefined;
    redirectUri: string | undefined;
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
      identityUrl: process.env.KT_IDENTITY_URL,
      baseUrl: process.env.KT_API_BASE_URL,
      clientId: process.env.KT_CLIENT_ID,
      clientSecret: process.env.KT_CLIENT_SECRET,
      privateKeyPath: process.env.KT_PRIVATE_KEY_PATH,
      redirectUri: process.env.KT_REDIRECT_URI,
    },
  };
  return cached;
}
