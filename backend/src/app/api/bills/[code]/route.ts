import { ensureSchema, getSql } from "@/lib/db";
import { corsPreflight, jsonError, jsonOk } from "@/lib/http";

export const dynamic = "force-dynamic";

export async function OPTIONS() {
  return corsPreflight();
}

export async function GET(
  _request: Request,
  context: { params: Promise<{ code: string }> }
) {
  try {
    const { code } = await context.params;
    const cleanCode = code.trim().toLowerCase();
    if (!cleanCode) return jsonError("Kode tagihan tidak valid.", 400);

    await ensureSchema();
    const sql = getSql();
    const rows = await sql`
      SELECT code, bill_title, payload, created_at, updated_at
      FROM shared_bills
      WHERE code = ${cleanCode}
      LIMIT 1
    `;
    if (rows.length === 0) {
      return jsonError("Link tagihan tidak ditemukan.", 404);
    }
    const row = rows[0] as Record<string, unknown>;
    return jsonOk({
      code: String(row.code),
      billTitle: String(row.bill_title),
      payload: row.payload,
      createdAt: row.created_at ? new Date(String(row.created_at)).toISOString() : null,
      updatedAt: row.updated_at ? new Date(String(row.updated_at)).toISOString() : null,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat tagihan.";
    return jsonError(message, 500);
  }
}
