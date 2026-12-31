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

    const [
      userCounts,
      pendingSubs,
      todayUsage,
      allTimeUsage,
      sharedBillsCount,
      dailyTrend,
      endpointBreakdown,
      recentLogs,
      recentSharedBills,
    ] = await Promise.all([
      sql`
        SELECT
          COUNT(*)::INT AS total_users,
          COUNT(*) FILTER (WHERE plan = 'pro')::INT AS pro_users,
          COUNT(*) FILTER (WHERE is_active = FALSE)::INT AS suspended_users
        FROM users
      `,
      sql`
        SELECT COUNT(*)::INT AS pending_count, COALESCE(SUM(amount_idr), 0)::BIGINT AS active_revenue_idr
        FROM subscriptions
        WHERE status = 'pending'
      `,
      sql`
        SELECT
          COALESCE(SUM(request_count), 0)::INT AS requests,
          COALESCE(SUM(prompt_tokens), 0)::BIGINT AS prompt_tokens,
          COALESCE(SUM(completion_tokens), 0)::BIGINT AS completion_tokens,
          COALESCE(SUM(total_tokens), 0)::BIGINT AS total_tokens
        FROM ai_usage_daily
        WHERE usage_date = ${today}
      `,
      sql`
        SELECT
          COALESCE(SUM(request_count), 0)::INT AS requests,
          COALESCE(SUM(prompt_tokens), 0)::BIGINT AS prompt_tokens,
          COALESCE(SUM(completion_tokens), 0)::BIGINT AS completion_tokens,
          COALESCE(SUM(total_tokens), 0)::BIGINT AS total_tokens
        FROM ai_usage_daily
      `,
      sql`SELECT COUNT(*)::INT AS total_bills FROM shared_bills`,
      sql`
        SELECT
          usage_date,
          COALESCE(SUM(request_count), 0)::INT AS requests,
          COALESCE(SUM(prompt_tokens), 0)::BIGINT AS prompt_tokens,
          COALESCE(SUM(completion_tokens), 0)::BIGINT AS completion_tokens,
          COALESCE(SUM(total_tokens), 0)::BIGINT AS total_tokens
        FROM ai_usage_daily
        GROUP BY usage_date
        ORDER BY usage_date DESC
        LIMIT 14
      `,
      sql`
        SELECT
          endpoint,
          provider,
          model,
          COUNT(*)::INT AS calls,
          COALESCE(SUM(prompt_tokens), 0)::BIGINT AS prompt_tokens,
          COALESCE(SUM(completion_tokens), 0)::BIGINT AS completion_tokens,
          COALESCE(SUM(total_tokens), 0)::BIGINT AS total_tokens
        FROM ai_usage_logs
        GROUP BY endpoint, provider, model
        ORDER BY total_tokens DESC
      `,
      sql`
        SELECT
          l.id, l.endpoint, l.provider, l.model,
          l.prompt_tokens, l.completion_tokens, l.total_tokens,
          l.usage_date, l.created_at,
          u.email AS user_email, u.name AS user_name
        FROM ai_usage_logs l
        LEFT JOIN users u ON u.id = l.user_id
        ORDER BY l.created_at DESC
        LIMIT 50
      `,
      sql`
        SELECT
          b.code, b.bill_title, b.created_at, b.updated_at,
          u.email AS owner_email
        FROM shared_bills b
        LEFT JOIN users u ON u.id = b.user_id
        ORDER BY b.updated_at DESC
        LIMIT 30
      `,
    ]);

    const uc = (userCounts[0] ?? {}) as Record<string, unknown>;
    const ps = (pendingSubs[0] ?? {}) as Record<string, unknown>;
    const tu = (todayUsage[0] ?? {}) as Record<string, unknown>;
    const au = (allTimeUsage[0] ?? {}) as Record<string, unknown>;
    const sb = (sharedBillsCount[0] ?? {}) as Record<string, unknown>;

    return jsonOk({
      admin,
      today,
      kpis: {
        totalUsers: Number(uc.total_users ?? 0),
        proUsers: Number(uc.pro_users ?? 0),
        suspendedUsers: Number(uc.suspended_users ?? 0),
        pendingUpgrades: Number(ps.pending_count ?? 0),
        sharedBills: Number(sb.total_bills ?? 0),
        todayRequests: Number(tu.requests ?? 0),
        todayPromptTokens: Number(tu.prompt_tokens ?? 0),
        todayCompletionTokens: Number(tu.completion_tokens ?? 0),
        todayTotalTokens: Number(tu.total_tokens ?? 0),
        allTimeRequests: Number(au.requests ?? 0),
        allTimeTotalTokens: Number(au.total_tokens ?? 0),
      },
      dailyTrend: [...dailyTrend].reverse().map((r) => {
        const row = r as Record<string, unknown>;
        return {
          usageDate: String(row.usage_date),
          requests: Number(row.requests ?? 0),
          promptTokens: Number(row.prompt_tokens ?? 0),
          completionTokens: Number(row.completion_tokens ?? 0),
          totalTokens: Number(row.total_tokens ?? 0),
        };
      }),
      endpointBreakdown: endpointBreakdown.map((r) => {
        const row = r as Record<string, unknown>;
        return {
          endpoint: String(row.endpoint),
          provider: String(row.provider),
          model: String(row.model),
          calls: Number(row.calls ?? 0),
          promptTokens: Number(row.prompt_tokens ?? 0),
          completionTokens: Number(row.completion_tokens ?? 0),
          totalTokens: Number(row.total_tokens ?? 0),
        };
      }),
      recentLogs: recentLogs.map((r) => {
        const row = r as Record<string, unknown>;
        return {
          id: String(row.id),
          userEmail: row.user_email ? String(row.user_email) : "-",
          userName: row.user_name ? String(row.user_name) : "-",
          endpoint: String(row.endpoint),
          provider: String(row.provider),
          model: String(row.model),
          promptTokens: Number(row.prompt_tokens ?? 0),
          completionTokens: Number(row.completion_tokens ?? 0),
          totalTokens: Number(row.total_tokens ?? 0),
          usageDate: String(row.usage_date),
          createdAt: row.created_at ? new Date(String(row.created_at)).toISOString() : "",
        };
      }),
      recentSharedBills: recentSharedBills.map((r) => {
        const row = r as Record<string, unknown>;
        return {
          code: String(row.code),
          billTitle: String(row.bill_title),
          ownerEmail: row.owner_email ? String(row.owner_email) : "Guest",
          updatedAt: row.updated_at ? new Date(String(row.updated_at)).toISOString() : "",
        };
      }),
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat data CMS.";
    return jsonError(message, 500);
  }
}
