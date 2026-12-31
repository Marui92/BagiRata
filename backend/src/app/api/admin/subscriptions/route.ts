import { requireAdminSession } from "@/lib/admin";
import { ensureSchema, getSql } from "@/lib/db";
import { jsonError, jsonOk } from "@/lib/http";

export const dynamic = "force-dynamic";

export async function GET(request: Request) {
  const admin = await requireAdminSession(request);
  if (!admin) return jsonError("Unauthorized Admin", 401);

  try {
    await ensureSchema();
    const sql = getSql();
    const rows = await sql`
      SELECT
        s.id, s.user_id, s.plan_code, s.status, s.amount_idr,
        s.payment_method, s.voucher_code, s.reference_code,
        s.starts_at, s.expires_at, s.created_at,
        u.email AS user_email, u.name AS user_name, u.plan AS current_user_plan
      FROM subscriptions s
      LEFT JOIN users u ON u.id = s.user_id
      ORDER BY
        CASE WHEN s.status = 'pending' THEN 0 ELSE 1 END,
        s.created_at DESC
      LIMIT 150
    `;

    const subscriptions = rows.map((r) => {
      const row = r as Record<string, unknown>;
      return {
        id: String(row.id),
        userId: String(row.user_id),
        userEmail: row.user_email ? String(row.user_email) : "-",
        userName: row.user_name ? String(row.user_name) : "-",
        currentUserPlan: row.current_user_plan ? String(row.current_user_plan) : "free",
        planCode: String(row.plan_code),
        status: String(row.status),
        amountIdr: Number(row.amount_idr ?? 0),
        paymentMethod: row.payment_method ? String(row.payment_method) : "-",
        voucherCode: row.voucher_code ? String(row.voucher_code) : null,
        referenceCode: row.reference_code ? String(row.reference_code) : null,
        startsAt: row.starts_at ? new Date(String(row.starts_at)).toISOString() : null,
        expiresAt: row.expires_at ? new Date(String(row.expires_at)).toISOString() : null,
        createdAt: row.created_at ? new Date(String(row.created_at)).toISOString() : "",
      };
    });

    return jsonOk({ subscriptions });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat data langganan.";
    return jsonError(message, 500);
  }
}
