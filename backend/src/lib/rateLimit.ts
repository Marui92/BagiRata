import { ensureSchema, getSql } from "./db";

export function getClientIp(request: Request): string {
  const forwarded = request.headers.get("x-forwarded-for");
  if (forwarded) {
    return forwarded.split(",")[0]?.trim() || "unknown";
  }
  return request.headers.get("x-real-ip")?.trim() || "unknown";
}

/**
 * Postgres-backed sliding window rate limiter for auth endpoints (no extra Redis required).
 */
export async function checkRateLimit(
  request: Request,
  bucket: string,
  maxAttempts = 15,
  windowSeconds = 900
): Promise<{ allowed: boolean; retryAfterSeconds: number }> {
  try {
    await ensureSchema();
    const sql = getSql();
    const key = `${bucket}:${getClientIp(request)}`;

    const rows = await sql`
      INSERT INTO auth_rate_limits (rate_key, attempts, window_start)
      VALUES (${key}, 1, NOW())
      ON CONFLICT (rate_key)
      DO UPDATE SET
        attempts = CASE
          WHEN auth_rate_limits.window_start + (${windowSeconds} * INTERVAL '1 second') < NOW() THEN 1
          ELSE auth_rate_limits.attempts + 1
        END,
        window_start = CASE
          WHEN auth_rate_limits.window_start + (${windowSeconds} * INTERVAL '1 second') < NOW() THEN NOW()
          ELSE auth_rate_limits.window_start
        END
      RETURNING attempts, EXTRACT(EPOCH FROM (window_start + (${windowSeconds} * INTERVAL '1 second') - NOW()))::INT AS retry_after
    `;

    const row = rows[0] as Record<string, unknown> | undefined;
    const attempts = Number(row?.attempts ?? 1);
    const retryAfter = Math.max(1, Number(row?.retry_after ?? windowSeconds));
    return {
      allowed: attempts <= maxAttempts,
      retryAfterSeconds: retryAfter,
    };
  } catch {
    // Fail open if DB unavailable so normal error path surfaces
    return { allowed: true, retryAfterSeconds: 0 };
  }
}
