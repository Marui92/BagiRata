import { requireAdminSession } from "@/lib/admin";
import { ensureSchema, getSql } from "@/lib/db";
import { jsonError, jsonOk } from "@/lib/http";
import { getWibDateString } from "@/lib/quota";

export const dynamic = "force-dynamic";

export async function GET(request: Request) {
  const admin = await requireAdminSession(request);
  if (!admin) return jsonError("Unauthorized Admin", 401);

  try {
    await ensureSchema();
    const sql = getSql();
    const today = getWibDateString();
    const { searchParams } = new URL(request.url);
    const q = (searchParams.get("q") ?? "").trim().toLowerCase();
    const planFilter = (searchParams.get("plan") ?? "all").trim().toLowerCase();

    const rows = await sql`
      SELECT
        u.id, u.email, u.name, u.plan, u.daily_ai_limit, u.plan_expires_at,
        u.role, u.is_active, u.created_at,
        COALESCE(today_u.request_count, 0)::INT AS today_requests,
        COALESCE(today_u.total_tokens, 0)::BIGINT AS today_tokens,
        COALESCE(total_u.requests, 0)::INT AS total_requests,
        COALESCE(total_u.tokens, 0)::BIGINT AS total_tokens,
        (u.google_sub IS NOT NULL) AS has_google
      FROM users u
      LEFT JOIN ai_usage_daily today_u
        ON today_u.user_id = u.id AND today_u.usage_date = ${today}
      LEFT JOIN (
        SELECT user_id, SUM(request_count)::INT AS requests, SUM(total_tokens)::BIGINT AS tokens
        FROM ai_usage_daily
        GROUP BY user_id
      ) total_u ON total_u.user_id = u.id
      ORDER BY u.created_at DESC
      LIMIT 200
    `;

    const users = rows
      .map((r) => {
        const row = r as Record<string, unknown>;
        return {
          id: String(row.id),
          email: String(row.email),
          name: String(row.name),
          plan: String(row.plan ?? "free"),
          dailyAiLimit: Number(row.daily_ai_limit ?? 30),
          planExpiresAt: row.plan_expires_at ? new Date(String(row.plan_expires_at)).toISOString() : null,
          role: String(row.role ?? "user"),
          isActive: row.is_active === undefined ? true : Boolean(row.is_active),
          hasGoogle: Boolean(row.has_google),
          todayRequests: Number(row.today_requests ?? 0),
          todayTokens: Number(row.today_tokens ?? 0),
          totalRequests: Number(row.total_requests ?? 0),
          totalTokens: Number(row.total_tokens ?? 0),
          createdAt: row.created_at ? new Date(String(row.created_at)).toISOString() : "",
        };
      })
      .filter((u) => {
        if (planFilter !== "all" && u.plan.toLowerCase() !== planFilter) return false;
        if (q && !u.email.toLowerCase().includes(q) && !u.name.toLowerCase().includes(q)) return false;
        return true;
      });

    return jsonOk({ users });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat daftar user.";
    return jsonError(message, 500);
  }
}
