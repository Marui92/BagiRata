import crypto from "node:crypto";
import { ensureSchema, getSql } from "./db";
import type { UserRecord } from "./auth";
import { getActiveServerAiInfo, type AiTokenUsage } from "./ai";

export interface QuotaSnapshot {
  used: number;
  limit: number;
  remaining: number;
  usageDate: string;
  serverAiReady: boolean;
  provider: string;
  model: string;
}

/**
 * Current YYYY-MM-DD in WIB (UTC+7) so daily quotas reset at midnight Indonesia time.
 */
export function getWibDateString(now: Date = new Date()): string {
  const wibMillis = now.getTime() + 7 * 60 * 60 * 1000;
  return new Date(wibMillis).toISOString().slice(0, 10);
}

export async function getUserQuota(user: UserRecord): Promise<QuotaSnapshot> {
  await ensureSchema();
  const sql = getSql();
  const usageDate = getWibDateString();
  const rows = await sql`
    SELECT request_count
    FROM ai_usage_daily
    WHERE user_id = ${user.id} AND usage_date = ${usageDate}
    LIMIT 1
  `;
  const used = rows.length > 0 ? Number((rows[0] as Record<string, unknown>).request_count ?? 0) : 0;
  const limit = Math.max(1, user.dailyAiLimit);
  const aiInfo = getActiveServerAiInfo();

  return {
    used,
    limit,
    remaining: Math.max(0, limit - used),
    usageDate,
    serverAiReady: aiInfo.ready,
    provider: aiInfo.provider,
    model: aiInfo.model,
  };
}

/**
 * Atomically checks and consumes 1 AI quota unit for today.
 * Returns `{ allowed: true, quota }` or `{ allowed: false, quota }`.
 */
export async function consumeAiQuota(
  user: UserRecord,
  endpoint: string
): Promise<{ allowed: boolean; quota: QuotaSnapshot }> {
  await ensureSchema();
  const sql = getSql();
  const usageDate = getWibDateString();
  const limit = Math.max(1, user.dailyAiLimit);
  const aiInfo = getActiveServerAiInfo();

  const updated = await sql`
    INSERT INTO ai_usage_daily (user_id, usage_date, request_count, last_endpoint, updated_at)
    VALUES (${user.id}, ${usageDate}, 1, ${endpoint}, NOW())
    ON CONFLICT (user_id, usage_date)
    DO UPDATE SET
      request_count = ai_usage_daily.request_count + 1,
      last_endpoint = ${endpoint},
      updated_at = NOW()
    WHERE ai_usage_daily.request_count < ${limit}
    RETURNING request_count
  `;

  if (updated.length === 0) {
    const current = await getUserQuota(user);
    return { allowed: false, quota: current };
  }

  const used = Number((updated[0] as Record<string, unknown>).request_count ?? 1);
  return {
    allowed: true,
    quota: {
      used,
      limit,
      remaining: Math.max(0, limit - used),
      usageDate,
      serverAiReady: aiInfo.ready,
      provider: aiInfo.provider,
      model: aiInfo.model,
    },
  };
}

/**
 * Persists detailed per-call token usage into `ai_usage_logs` and increments daily totals
 * in `ai_usage_daily` for the Admin CMS analytics dashboard.
 */
export async function recordAiTokenUsage(params: {
  userId: string;
  endpoint: string;
  provider: string;
  model: string;
  usage: AiTokenUsage;
}): Promise<void> {
  try {
    await ensureSchema();
    const sql = getSql();
    const usageDate = getWibDateString();
    const logId = crypto.randomUUID();
    const promptTokens = Math.max(0, Math.round(params.usage.promptTokens));
    const completionTokens = Math.max(0, Math.round(params.usage.completionTokens));
    const totalTokens = Math.max(promptTokens + completionTokens, Math.round(params.usage.totalTokens));

    await sql`
      UPDATE ai_usage_daily
      SET
        prompt_tokens = prompt_tokens + ${promptTokens},
        completion_tokens = completion_tokens + ${completionTokens},
        total_tokens = total_tokens + ${totalTokens},
        updated_at = NOW()
      WHERE user_id = ${params.userId} AND usage_date = ${usageDate}
    `;

    await sql`
      INSERT INTO ai_usage_logs (
        id, user_id, endpoint, provider, model, prompt_tokens, completion_tokens, total_tokens, usage_date
      )
      VALUES (
        ${logId}, ${params.userId}, ${params.endpoint}, ${params.provider}, ${params.model},
        ${promptTokens}, ${completionTokens}, ${totalTokens}, ${usageDate}
      )
    `;
  } catch (err) {
    // Non-fatal: never break user AI response if telemetry logging hiccups, but log for observability
    console.error("[recordAiTokenUsage] failed:", err);
  }
}
