import { jwtVerify, SignJWT } from "jose";
import { cookies } from "next/headers";
import { normalizeEmail, type UserRecord } from "./auth";

export const ADMIN_COOKIE_NAME = "bagirata_admin_session";

function getAdminJwtKey(): Uint8Array {
  const secret = process.env.JWT_SECRET?.trim() || process.env.ADMIN_SECRET?.trim();
  if (!secret || secret.length < 16) {
    throw new Error("JWT_SECRET atau ADMIN_SECRET belum dikonfigurasi.");
  }
  return new TextEncoder().encode(secret);
}

export function getAdminEmails(): Set<string> {
  const raw = process.env.ADMIN_EMAILS?.trim() || "risqigatez@gmail.com";
  return new Set(
    raw
      .split(",")
      .map((e) => normalizeEmail(e))
      .filter(Boolean)
  );
}

export function isUserAdmin(user: Pick<UserRecord, "email" | "role">): boolean {
  return user.role === "admin" || getAdminEmails().has(normalizeEmail(user.email));
}

export function verifyAdminSecret(candidate: string): boolean {
  const configured = process.env.ADMIN_SECRET?.trim();
  if (!configured) return false;
  return candidate.trim() === configured;
}

export async function signAdminSessionToken(subject: string, label: string): Promise<string> {
  return new SignJWT({ role: "admin", label })
    .setProtectedHeader({ alg: "HS256" })
    .setSubject(subject)
    .setIssuer("bagirata-admin")
    .setIssuedAt()
    .setExpirationTime("7d")
    .sign(getAdminJwtKey());
}

export async function verifyAdminSessionToken(token: string): Promise<{ sub: string; label: string } | null> {
  try {
    const { payload } = await jwtVerify(token, getAdminJwtKey(), {
      issuer: "bagirata-admin",
    });
    if (payload.role !== "admin" || !payload.sub) return null;
    return {
      sub: payload.sub,
      label: typeof payload.label === "string" ? payload.label : "Admin",
    };
  } catch {
    return null;
  }
}

export async function requireAdminSession(request?: Request): Promise<{ sub: string; label: string } | null> {
  // 1. Check x-admin-secret header for automation/API access
  const headerSecret = request?.headers.get("x-admin-secret");
  if (headerSecret && verifyAdminSecret(headerSecret)) {
    return { sub: "secret-admin", label: "Admin Secret" };
  }

  // 2. Check HttpOnly admin session cookie
  const cookieStore = await cookies();
  const cookieToken = cookieStore.get(ADMIN_COOKIE_NAME)?.value;
  if (!cookieToken) return null;
  return verifyAdminSessionToken(cookieToken);
}
