import jwt from "jsonwebtoken";
import { TtlCache } from "../cache/ttlCache";

const devTokenCache = new TtlCache<string>(12 * 60 * 60 * 1000, 4);

export function isAppleMusicConfigured(): boolean {
  return Boolean(
    process.env.APPLE_TEAM_ID &&
    process.env.APPLE_KEY_ID &&
    process.env.APPLE_PRIVATE_KEY_BASE64
  );
}

export function getAppleDeveloperToken(): string | null {
  if (!isAppleMusicConfigured()) return null;
  const cached = devTokenCache.get("apple_dev_token");
  if (cached) return cached;

  const teamId = process.env.APPLE_TEAM_ID!;
  const keyId = process.env.APPLE_KEY_ID!;
  const privateKeyPem = Buffer.from(process.env.APPLE_PRIVATE_KEY_BASE64!, "base64").toString("utf8");

  const token = jwt.sign({}, privateKeyPem, {
    algorithm: "ES256",
    expiresIn: "12h",
    issuer: teamId,
    header: {
      alg: "ES256",
      kid: keyId,
    },
  });

  devTokenCache.set("apple_dev_token", token);
  return token;
}

export function parseIsoDurationMs(iso?: string): number {
  if (!iso) return 0;
  const m = /^PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?$/.exec(iso.trim());
  if (!m) return 0;
  const h = Number(m[1] ?? 0);
  const min = Number(m[2] ?? 0);
  const s = Number(m[3] ?? 0);
  return (h * 3600 + min * 60 + s) * 1000;
}
