import { ensureSchema, getSql } from "@/lib/db";
import BillViewerClient, { type SharedBillPayload } from "./BillViewerClient";

export const dynamic = "force-dynamic";

export default async function SharedBillPage({
  params,
}: {
  params: Promise<{ code: string }>;
}) {
  const { code } = await params;
  const cleanCode = code.trim().toLowerCase();

  let billTitle = "";
  let payload: SharedBillPayload | null = null;
  let updatedAt: string | null = null;

  try {
    await ensureSchema();
    const sql = getSql();
    const rows = await sql`
      SELECT bill_title, payload, updated_at
      FROM shared_bills
      WHERE code = ${cleanCode}
      LIMIT 1
    `;
    if (rows.length > 0) {
      const row = rows[0] as Record<string, unknown>;
      billTitle = String(row.bill_title ?? "Split Bill BagiRata");
      payload = (row.payload ?? null) as SharedBillPayload | null;
      updatedAt = row.updated_at ? new Date(String(row.updated_at)).toISOString() : null;
    }
  } catch {
    payload = null;
  }

  if (!payload) {
    return (
      <main style={{ maxWidth: 480, margin: "72px auto", padding: "0 20px", textAlign: "center" }}>
        <div
          style={{
            background: "#FFFFFF",
            borderRadius: 24,
            padding: 32,
            boxShadow: "0 8px 30px rgba(15, 23, 42, 0.08)",
          }}
        >
          <h1 style={{ margin: "0 0 8px", fontSize: 22, color: "#0F172A" }}>Link Tagihan Tidak Ditemukan</h1>
          <p style={{ margin: 0, color: "#64748B", fontSize: 14 }}>
            Kode tagihan <code>{cleanCode}</code> mungkin sudah dihapus atau salah ketik.
          </p>
        </div>
      </main>
    );
  }

  return (
    <BillViewerClient
      code={cleanCode}
      billTitle={billTitle}
      initialPayload={payload}
      updatedAt={updatedAt}
    />
  );
}
