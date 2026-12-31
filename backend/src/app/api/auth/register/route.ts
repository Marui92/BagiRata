import crypto from "node:crypto";
import {
  getDefaultDailyAiLimit,
  hashPassword,
  isValidEmail,
  mapUserRow,
  normalizeEmail,
  signAccessToken,
} from "@/lib/auth";
import { ensureSchema, getSql } from "@/lib/db";
import { corsPreflight, jsonError, jsonOk } from "@/lib/http";
import { getUserQuota } from "@/lib/quota";
import { checkRateLimit } from "@/lib/rateLimit";

export async function OPTIONS() {
  return corsPreflight();
}

export async function POST(request: Request) {
  try {
    const rl = await checkRateLimit(request, "register", 10, 900);
    if (!rl.allowed) {
      return jsonError("Terlalu banyak pendaftaran dari IP ini. Coba lagi nanti.", 429);
    }

    const body = (await request.json()) as {
      name?: string;
      email?: string;
      password?: string;
    };

    const name = (body.name ?? "").trim();
    const email = normalizeEmail(body.email ?? "");
    const password = body.password ?? "";

    if (name.length < 2) {
      return jsonError("Nama minimal 2 karakter.", 400);
    }
    if (!isValidEmail(email)) {
      return jsonError("Format email tidak valid.", 400);
    }
    if (password.length < 6) {
      return jsonError("Password minimal 6 karakter.", 400);
    }

    await ensureSchema();
    const sql = getSql();

    const existing = await sql`
      SELECT id FROM users WHERE email = ${email} LIMIT 1
    `;
    if (existing.length > 0) {
      return jsonError("Email sudah terdaftar. Silakan masuk dengan akun tersebut.", 409);
    }

    const userId = crypto.randomUUID();
    const passwordHash = hashPassword(password);
    const defaultLimit = getDefaultDailyAiLimit();

    const inserted = await sql`
      INSERT INTO users (id, email, name, password_hash, plan, daily_ai_limit)
      VALUES (${userId}, ${email}, ${name}, ${passwordHash}, 'free', ${defaultLimit})
      RETURNING id, email, name, avatar_url, plan, daily_ai_limit, plan_expires_at, created_at
    `;

    const user = mapUserRow(inserted[0] as Record<string, unknown>);
    const token = await signAccessToken(user);
    const quota = await getUserQuota(user);

    return jsonOk({ token, user, quota }, 201);
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal mendaftarkan akun.";
    return jsonError(message, 500);
  }
}
