import crypto from "node:crypto";
import { requireAdminSession } from "@/lib/admin";
import { mapUserRow } from "@/lib/auth";
import { ensureSchema, getSql } from "@/lib/db";
import { jsonError, jsonOk } from "@/lib/http";

export async function PATCH(
  request: Request,
  context: { params: Promise<{ id: string }> }
) {
  const admin = await requireAdminSession(request);
  if (!admin) return jsonError("Unauthorized Admin", 401);

  try {
    const { id } = await context.params;
    const body = (await request.json()) as {
      plan?: "free" | "pro";
      dailyAiLimit?: number;
      extendDays?: number;
      isActive?: boolean;
      role?: "user" | "admin";
    };

    await ensureSchema();
    const sql = getSql();
    const existingRows = await sql`
      SELECT id, email, name, avatar_url, plan, daily_ai_limit, plan_expires_at, role, is_active, created_at
      FROM users WHERE id = ${id} LIMIT 1
    `;
    if (existingRows.length === 0) {
      return jsonError("User tidak ditemukan.", 404);
    }
    const existing = mapUserRow(existingRows[0] as Record<string, unknown>);

    const nextPlan = body.plan ?? existing.plan;
    const nextLimit =
      typeof body.dailyAiLimit === "number" && body.dailyAiLimit > 0
        ? Math.round(body.dailyAiLimit)
        : nextPlan === "pro" && existing.dailyAiLimit < 300
          ? 300
          : nextPlan === "free" && existing.plan === "pro"
            ? 30
            : existing.dailyAiLimit;
    const nextActive = typeof body.isActive === "boolean" ? body.isActive : existing.isActive;
    const nextRole = body.role ?? existing.role;

    let nextExpiresAt = existing.planExpiresAt;
    if (nextPlan === "free") {
      nextExpiresAt = null;
    } else if (typeof body.extendDays === "number" && body.extendDays > 0) {
      const base =
        existing.planExpiresAt && Date.parse(existing.planExpiresAt) > Date.now()
          ? new Date(existing.planExpiresAt)
          : new Date();
      nextExpiresAt = new Date(base.getTime() + body.extendDays * 24 * 60 * 60 * 1000).toISOString();

      await sql`
        INSERT INTO subscriptions (id, user_id, plan_code, status, amount_idr, payment_method, reference_code, starts_at, expires_at)
        VALUES (${crypto.randomUUID()}, ${id}, 'pro_admin', 'active', 0, 'admin_grant', ${`ADM-${Date.now().toString(36).toUpperCase()}`}, NOW(), ${nextExpiresAt}::timestamptz)
      `;
    }

    const updated = await sql`
      UPDATE users
      SET
        plan = ${nextPlan},
        daily_ai_limit = ${nextLimit},
        plan_expires_at = ${nextExpiresAt ? nextExpiresAt : null}::timestamptz,
        is_active = ${nextActive},
        role = ${nextRole},
        updated_at = NOW()
      WHERE id = ${id}
      RETURNING id, email, name, avatar_url, plan, daily_ai_limit, plan_expires_at, role, is_active, created_at
    `;

    return jsonOk({ ok: true, user: mapUserRow(updated[0] as Record<string, unknown>) });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal mengubah data user.";
    return jsonError(message, 500);
  }
}

export async function DELETE(
  request: Request,
  context: { params: Promise<{ id: string }> }
) {
  const admin = await requireAdminSession(request);
  if (!admin) return jsonError("Unauthorized Admin", 401);

  try {
    const { id } = await context.params;
    await ensureSchema();
    const sql = getSql();
    await sql`DELETE FROM users WHERE id = ${id}`;
    return jsonOk({ ok: true, deletedId: id });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal menghapus user.";
    return jsonError(message, 500);
  }
}
