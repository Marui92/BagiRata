import { requireAuthUser } from "@/lib/auth";
import { ensureSchema, getSql } from "@/lib/db";
import { corsPreflight, jsonError, jsonOk } from "@/lib/http";

export const dynamic = "force-dynamic";

export async function OPTIONS() {
  return corsPreflight();
}

export async function GET(request: Request) {
  const user = await requireAuthUser(request);
  if (!user) {
    return jsonError("Unauthorized", 401);
  }

  try {
    await ensureSchema();
    const sql = getSql();
    const rows = await sql`
      SELECT payload, updated_at
      FROM user_sync_state
      WHERE user_id = ${user.id}
      LIMIT 1
    `;
    if (rows.length === 0) {
      return jsonOk({ payload: null, updatedAt: null });
    }
    const row = rows[0] as Record<string, unknown>;
    return jsonOk({
      payload: row.payload ?? null,
      updatedAt: row.updated_at ? new Date(String(row.updated_at)).toISOString() : null,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal mengambil data sync.";
    return jsonError(message, 500);
  }
}

export async function PUT(request: Request) {
  const user = await requireAuthUser(request);
  if (!user) {
    return jsonError("Unauthorized", 401);
  }

  try {
    const body = (await request.json()) as { payload?: Record<string, unknown> };
    if (!body.payload || typeof body.payload !== "object") {
      return jsonError("Payload sync wajib berupa objek JSON.", 400);
    }

    await ensureSchema();
    const sql = getSql();
    const serialized = JSON.stringify(body.payload);

    const rows = await sql`
      INSERT INTO user_sync_state (user_id, payload, updated_at)
      VALUES (${user.id}, ${serialized}::jsonb, NOW())
      ON CONFLICT (user_id)
      DO UPDATE SET
        payload = EXCLUDED.payload,
        updated_at = NOW()
      RETURNING updated_at
    `;

    const updatedAt = rows[0]
      ? new Date(String((rows[0] as Record<string, unknown>).updated_at)).toISOString()
      : new Date().toISOString();

    return jsonOk({ ok: true, updatedAt });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal menyimpan data sync.";
    return jsonError(message, 500);
  }
}
