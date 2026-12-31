import {
  isValidEmail,
  mapUserRow,
  normalizeEmail,
  signAccessToken,
  verifyPassword,
} from "@/lib/auth";
import { ensureSchema, getSql } from "@/lib/db";
import { corsPreflight, jsonError, jsonOk } from "@/lib/http";
import { getUserQuota } from "@/lib/quota";

export async function OPTIONS() {
  return corsPreflight();
}

export async function POST(request: Request) {
  try {
    const body = (await request.json()) as {
      email?: string;
      password?: string;
    };

    const email = normalizeEmail(body.email ?? "");
    const password = body.password ?? "";

    if (!isValidEmail(email) || !password) {
      return jsonError("Email dan password wajib diisi.", 400);
    }

    await ensureSchema();
    const sql = getSql();

    const rows = await sql`
      SELECT id, email, name, password_hash, avatar_url, plan, daily_ai_limit, plan_expires_at, created_at
      FROM users
      WHERE email = ${email}
      LIMIT 1
    `;

    if (rows.length === 0) {
      return jsonError("Email atau password salah.", 401);
    }

    const row = rows[0] as Record<string, unknown>;
    const storedHash = row.password_hash ? String(row.password_hash) : null;
    if (!storedHash) {
      return jsonError("Akun ini terdaftar lewat Google Sign-In. Silakan masuk dengan Google.", 401);
    }
    if (!verifyPassword(password, storedHash)) {
      return jsonError("Email atau password salah.", 401);
    }

    const user = mapUserRow(row);
    const token = await signAccessToken(user);
    const quota = await getUserQuota(user);

    return jsonOk({ token, user, quota });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal masuk ke akun.";
    return jsonError(message, 500);
  }
}
