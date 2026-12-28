import { generateKeyPairSync, verify } from "node:crypto";
import { describe, expect, it } from "vitest";
import { seal, unseal } from "../../crypto";
import { mapActivities, pickAccount, signPayload, toIso, type KtAccount } from "./kuveytturk";

describe("Kuveyt Türk adapter", () => {
  it("signs accessToken + payload with RSA-SHA256 (base64)", () => {
    const { privateKey, publicKey } = generateKeyPairSync("rsa", { modulusLength: 2048 });
    const pem = privateKey.export({ type: "pkcs8", format: "pem" }).toString();
    const sig = signPayload("token123", "?beginDate=2026-10-01&endDate=2026-10-09&itemCount=500", pem);
    const ok = verify("sha256", Buffer.from("token123?beginDate=2026-10-01&endDate=2026-10-09&itemCount=500"), publicKey, Buffer.from(sig, "base64"));
    expect(ok).toBe(true);
  });

  it("reads Istanbul-local dates and moves date-only rows to noon", () => {
    expect(toIso("2026-10-09T00:00:00")).toBe("2026-10-09T09:00:00.000Z");
    expect(toIso("2026-10-09T23:15:00")).toBe("2026-10-09T20:15:00.000Z");
  });

  it("maps activities to stable, unique ids and kuruş amounts", () => {
    const row = { suffix: 1, date: "2026-10-09T00:00:00", description: " STARBUCKS MODA ", amount: -95.5, transactionReference: "enc", transactionId: "", transactionCode: "POS", seqNum: 0, fxCode: "TL" };
    const [a, b] = mapActivities([row, { ...row }]);
    expect(a.amountMinor).toBe(-9550);
    expect(a.description).toBe("STARBUCKS MODA");
    expect(a.externalId).not.toBe(b.externalId);
    expect(mapActivities([row])[0].externalId).toBe(a.externalId);
    expect(mapActivities([{ ...row, transactionId: "TX9" }])[0].externalId).toBe("kt:1:TX9");
  });

  it("picks the linked IBAN, else the first active TL account", () => {
    const acc = (suffix: number, iban: string, fxCode = "TL", isActive = true): KtAccount => ({ suffix, iban, fxCode, isActive, name: "", balance: 0 });
    const list = [acc(1, "TR11", "USD"), acc(2, "TR22"), acc(3, "TR33")];
    expect(pickAccount(list, "TR33")?.suffix).toBe(3);
    expect(pickAccount(list)?.suffix).toBe(2);
  });

  it("seals credentials so the database never holds raw tokens", () => {
    const sealed = seal('{"accessToken":"secret"}');
    expect(sealed).not.toContain("secret");
    expect(unseal(sealed)).toBe('{"accessToken":"secret"}');
  });
});
