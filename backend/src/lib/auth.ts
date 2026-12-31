import crypto from "node:crypto";
import { createRemoteJWKSet, jwtVerify, SignJWT } from "jose";
import { ensureSchema, getSql } from "./db";

export interface UserRecord {
  id: string;
  email: string;
  name: string;
  avatarUrl: string | null;
  plan: string;
  dailyAiLimit: number;
  planExpiresAt: string | null;
  role: string;
  isActive: boolean;
  createdAt: string;
}

const GOOGLE_JWKS = createRemoteJWKSet(
  new URL("https://www.googleapis.com/oauth2/v3/certs")
);

function getJwtSecretBytes(): Uint8Array {
  const secret = process.env.JWT_SECRET?.trim();
  if (!secret || secret.length < 16) {
    throw new Error("JWT_SECRET belum dikonfigurasi (minimal 16 karakter) di Environment Variables.");
  }
  return new TextEncoder().encode(secret);
}

export function normalizeEmail(raw: string): string {
  return raw.trim().toLowerCase();
}

export function isValidEmail(email: string): boolean {
  return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
}

export function hashPassword(password: string): string {
  const salt = crypto.randomBytes(16).toString("hex");
  const derived = crypto.scryptSync(password, salt, 64).toString("hex");
  return `scrypt$${salt}$${derived}`;
}

export function verifyPassword(password: string, storedHash: string | null): boolean {
  if (!storedHash) return false;
  const parts = storedHash.split("$");
  if (parts.length !== 3 || parts[0] !== "scrypt") return false;
  const [, salt, expectedHex] = parts;
  const derived = crypto.scryptSync(password, salt, 64);
  const expected = Buffer.from(expectedHex, "hex");
  if (derived.length !== expected.length) return false;
  return crypto.timingSafeEqual(derived, expected);
}

export async function signAccessToken(user: UserRecord): Promise<string> {
  return new SignJWT({
    email: user.email,
    name: user.name,
    plan: user.plan,
  })
    .setProtectedHeader({ alg: "HS256" })
    .setSubject(user.id)
    .setIssuer("bagirata-backend")
    .setIssuedAt()
    .setExpirationTime("30d")
    .sign(getJwtSecretBytes());
}

export async function verifyAccessToken(token: string): Promise<{ userId: string }> {
  const { payload } = await jwtVerify(token, getJwtSecretBytes(), {
    issuer: "bagirata-backend",
  });
  if (!payload.sub) {
    throw new Error("Token tidak valid");
  }
  return { userId: payload.sub };
}

export interface VerifiedGoogleProfile {
  sub: string;
  email: string;
  name: string;
  picture: string | null;
}

export async function verifyGoogleIdToken(idToken: string): Promise<VerifiedGoogleProfile> {
  const clientIds = (process.env.GOOGLE_CLIENT_ID ?? "")
    .split(",")
    .map((v) => v.trim())
    .filter(Boolean);

  const { payload } = await jwtVerify(idToken, GOOGLE_JWKS, {
    issuer: ["https://accounts.google.com", "accounts.google.com"],
    ...(clientIds.length > 0 ? { audience: clientIds } : {}),
  });

  const sub = typeof payload.sub === "string" ? payload.sub : "";
  const email = typeof payload.email === "string" ? normalizeEmail(payload.email) : "";
  const emailVerified = payload.email_verified === true || payload.email_verified === "true";
  if (!sub || !email || !emailVerified) {
    throw new Error("Token Google tidak valid atau email belum terverifikasi.");
  }

  const name =
    typeof payload.name === "string" && payload.name.trim()
      ? payload.name.trim()
      : email.split("@")[0];
  const picture = typeof payload.picture === "string" ? payload.picture : null;

  return { sub, email, name, picture };
}

export function getDefaultDailyAiLimit(): number {
  const parsed = Number.parseInt(process.env.DEFAULT_DAILY_AI_LIMIT ?? "30", 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : 30;
}

export function mapUserRow(row: Record<string, unknown>): UserRecord {
  return {
    id: String(row.id),
    email: String(row.email),
    name: String(row.name),
    avatarUrl: row.avatar_url ? String(row.avatar_url) : null,
    plan: String(row.plan ?? "free"),
    dailyAiLimit: Number(row.daily_ai_limit ?? getDefaultDailyAiLimit()),
    planExpiresAt: row.plan_expires_at ? new Date(String(row.plan_expires_at)).toISOString() : null,
    role: String(row.role ?? "user"),
    isActive: row.is_active === undefined ? true : Boolean(row.is_active),
    createdAt: row.created_at ? new Date(String(row.created_at)).toISOString() : new Date().toISOString(),
  };
}

export async function requireAuthUser(request: Request): Promise<UserRecord | null> {
  const authHeader = request.headers.get("authorization") ?? "";
  if (!authHeader.toLowerCase().startsWith("bearer ")) return null;
  const token = authHeader.slice(7).trim();
  if (!token) return null;

  try {
    const { userId } = await verifyAccessToken(token);
    await ensureSchema();
    const sql = getSql();
    const rows = await sql`
      SELECT id, email, name, avatar_url, plan, daily_ai_limit, plan_expires_at, role, is_active, created_at
      FROM users
      WHERE id = ${userId}
      LIMIT 1
    `;
    if (rows.length === 0) return null;
    const user = mapUserRow(rows[0] as Record<string, unknown>);
    if (!user.isActive) return null;
    if (user.plan === "pro" && user.planExpiresAt && Date.parse(user.planExpiresAt) <= Date.now()) {
      const defaultLimit = getDefaultDailyAiLimit();
      await sql`
        UPDATE users
        SET plan = 'free', daily_ai_limit = ${defaultLimit}, plan_expires_at = NULL, updated_at = NOW()
        WHERE id = ${user.id}
      `;
      return { ...user, plan: "free", dailyAiLimit: defaultLimit, planExpiresAt: null };
    }
    return user;
  } catch {
    return null;
  }
}
