import { getDefaultDailyAiLimit, mapUserRow, requireAuthUser } from "@/lib/auth";
import { ensureSchema, getSql } from "@/lib/db";
import { corsPreflight, jsonError, jsonOk } from "@/lib/http";
import { getUserQuota } from "@/lib/quota";
import { getSubscriptionOverview } from "@/lib/subscription";

export async function OPTIONS() {
  return corsPreflight();
}

export async function POST(request: Request) {
  const user = await requireAuthUser(request);
  if (!user) return jsonError("Silakan login terlebih dulu.", 401);

  try {
    await ensureSchema();
    const sql = getSql();
    const defaultLimit = getDefaultDailyAiLimit();

    await sql`
      UPDATE subscriptions
      SET status = 'cancelled', updated_at = NOW()
      WHERE user_id = ${user.id} AND status IN ('active', 'pending')
    `;

    const updatedRows = await sql`
      UPDATE users
      SET plan = 'free', daily_ai_limit = ${defaultLimit}, plan_expires_at = NULL, updated_at = NOW()
      WHERE id = ${user.id}
      RETURNING id, email, name, avatar_url, plan, daily_ai_limit, plan_expires_at, created_at
    `;

    const updatedUser = mapUserRow(updatedRows[0] as Record<string, unknown>);
    const overview = await getSubscriptionOverview(updatedUser);
    const quota = await getUserQuota(updatedUser);

    return jsonOk({
      message: "Langganan Pro dibatalkan. Akun kembali ke paket Free (30 request AI/hari).",
      ...overview,
      quota,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal membatalkan langganan.";
    return jsonError(message, 500);
  }
}
