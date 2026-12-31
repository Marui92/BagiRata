import { ensureSchema, getSql } from "@/lib/db";
import { corsPreflight, jsonError, jsonOk } from "@/lib/http";

export async function OPTIONS() {
  return corsPreflight();
}

export async function POST(
  request: Request,
  context: { params: Promise<{ code: string }> }
) {
  try {
    const { code } = await context.params;
    const cleanCode = code.trim().toLowerCase();
    const body = (await request.json()) as { personId?: string; isPaid?: boolean };
    const personId = (body.personId ?? "").trim();
    if (!cleanCode || !personId) {
      return jsonError("Kode tagihan dan personId wajib diisi.", 400);
    }

    await ensureSchema();
    const sql = getSql();
    const rows = await sql`
      SELECT payload FROM shared_bills WHERE code = ${cleanCode} LIMIT 1
    `;
    if (rows.length === 0) {
      return jsonError("Link tagihan tidak ditemukan.", 404);
    }

    const payload = ((rows[0] as Record<string, unknown>).payload ?? {}) as {
      people?: Array<Record<string, unknown>>;
    };
    const nextPaid = body.isPaid !== false;
    const updatedPeople = (payload.people ?? []).map((p) =>
      String(p.id) === personId
        ? {
            ...p,
            isPaid: nextPaid,
            selfReportedPaid: nextPaid,
            paidAtIso: nextPaid ? new Date().toISOString() : null,
          }
        : p
    );

    const updatedPayload = { ...payload, people: updatedPeople };
    await sql`
      UPDATE shared_bills
      SET payload = ${JSON.stringify(updatedPayload)}::jsonb, updated_at = NOW()
      WHERE code = ${cleanCode}
    `;

    return jsonOk({ ok: true, payload: updatedPayload });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memperbarui status pembayaran.";
    return jsonError(message, 500);
  }
}
