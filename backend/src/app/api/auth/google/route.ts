import crypto from "node:crypto";
import {
  getDefaultDailyAiLimit,
  mapUserRow,
  signAccessToken,
  verifyGoogleIdToken,
} from "@/lib/auth";
import { ensureSchema, getSql } from "@/lib/db";
import { corsPreflight, jsonError, jsonOk } from "@/lib/http";
import { getUserQuota } from "@/lib/quota";

export async function OPTIONS() {
  return corsPreflight();
}

export async function POST(request: Request) {
  try {
    const body = (await request.json()) as { idToken?: string };
    const idToken = (body.idToken ?? "").trim();
    if (!idToken) {
      return jsonError("Google ID Token wajib dikirim.", 400);
    }

    const googleProfile = await verifyGoogleIdToken(idToken);
    await ensureSchema();
    const sql = getSql();

    // Find by google_sub first, then by email (seamless account linking)
    const existing = await sql`
      SELECT id, email, name, avatar_url, plan, daily_ai_limit, plan_expires_at, created_at
      FROM users
      WHERE google_sub = ${googleProfile.sub} OR email = ${googleProfile.email}
      LIMIT 1
    `;

    let row: Record<string, unknown>;
    if (existing.length > 0) {
      const targetId = String((existing[0] as Record<string, unknown>).id);
      const updated = await sql`
        UPDATE users
        SET
          google_sub = ${googleProfile.sub},
          avatar_url = COALESCE(${googleProfile.picture}, avatar_url),
          updated_at = NOW()
        WHERE id = ${targetId}
        RETURNING id, email, name, avatar_url, plan, daily_ai_limit, plan_expires_at, created_at
      `;
      row = updated[0] as Record<string, unknown>;
    } else {
      const userId = crypto.randomUUID();
      const defaultLimit = getDefaultDailyAiLimit();
      const inserted = await sql`
        INSERT INTO users (id, email, name, google_sub, avatar_url, plan, daily_ai_limit)
        VALUES (${userId}, ${googleProfile.email}, ${googleProfile.name}, ${googleProfile.sub}, ${googleProfile.picture}, 'free', ${defaultLimit})
        RETURNING id, email, name, avatar_url, plan, daily_ai_limit, plan_expires_at, created_at
      `;
      row = inserted[0] as Record<string, unknown>;
    }

    const user = mapUserRow(row);
    const token = await signAccessToken(user);
    const quota = await getUserQuota(user);

    return jsonOk({ token, user, quota });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal verifikasi Google Sign-In.";
    return jsonError(message, 401);
  }
}
