import { requireAdminSession } from "@/lib/admin";
import { getDefaultDailyAiLimit } from "@/lib/auth";
import { ensureSchema, getSql } from "@/lib/db";
import { jsonError, jsonOk } from "@/lib/http";
import { findPlanByCode } from "@/lib/subscription";

export async function POST(
  request: Request,
  context: { params: Promise<{ id: string }> }
) {
  const admin = await requireAdminSession(request);
  if (!admin) return jsonError("Unauthorized Admin", 401);

  try {
    const { id } = await context.params;
    const body = (await request.json()) as { action?: "approve" | "reject" | "cancel" };
    const action = body.action;
    if (!action) return jsonError("Action wajib diisi (approve / reject / cancel).", 400);

    await ensureSchema();
    const sql = getSql();
    const rows = await sql`
      SELECT id, user_id, plan_code, status
      FROM subscriptions
      WHERE id = ${id}
      LIMIT 1
    `;
    if (rows.length === 0) return jsonError("Subscription tidak ditemukan.", 404);
    const sub = rows[0] as Record<string, unknown>;
    const userId = String(sub.user_id);
    const planCode = String(sub.plan_code);

    if (action === "approve") {
      const plan = findPlanByCode(planCode);
      const durationDays = plan?.durationDays ?? 30;
      const dailyLimit = plan?.dailyAiLimit ?? 300;
      const now = new Date();
      const expiresAt = new Date(now.getTime() + durationDays * 24 * 60 * 60 * 1000);

      await sql`
        UPDATE subscriptions
        SET status = 'active', starts_at = ${now.toISOString()}::timestamptz, expires_at = ${expiresAt.toISOString()}::timestamptz, updated_at = NOW()
        WHERE id = ${id}
      `;

      await sql`
        UPDATE users
        SET plan = 'pro', daily_ai_limit = ${dailyLimit}, plan_expires_at = ${expiresAt.toISOString()}::timestamptz, updated_at = NOW()
        WHERE id = ${userId}
      `;

      return jsonOk({
        ok: true,
        message: `Langganan disetujui! User aktif di BagiRata Pro (${dailyLimit}/hari) hingga ${expiresAt.toISOString().slice(0, 10)}.`,
      });
    }

    const nextStatus = action === "reject" ? "rejected" : "cancelled";
    await sql`
      UPDATE subscriptions
      SET status = ${nextStatus}, updated_at = NOW()
      WHERE id = ${id}
    `;

    if (action === "cancel") {
      const defaultLimit = getDefaultDailyAiLimit();
      await sql`
        UPDATE users
        SET plan = 'free', daily_ai_limit = ${defaultLimit}, plan_expires_at = NULL, updated_at = NOW()
        WHERE id = ${userId}
      `;
    }

    return jsonOk({ ok: true, message: `Status langganan diperbarui menjadi ${nextStatus}.` });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memproses aksi langganan.";
    return jsonError(message, 500);
  }
}
