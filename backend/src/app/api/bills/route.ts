import crypto from "node:crypto";
import { requireAuthUser } from "@/lib/auth";
import { ensureSchema, getSql } from "@/lib/db";
import { corsPreflight, jsonError, jsonOk } from "@/lib/http";

export async function OPTIONS() {
  return corsPreflight();
}

export async function POST(request: Request) {
  try {
    const user = await requireAuthUser(request);
    const body = (await request.json()) as {
      code?: string;
      billTitle?: string;
      payload?: Record<string, unknown>;
    };

    const billTitle = (body.billTitle ?? "").trim() || "Split Bill BagiRata";
    if (!body.payload || typeof body.payload !== "object") {
      return jsonError("Payload tagihan wajib diisi.", 400);
    }

    await ensureSchema();
    const sql = getSql();

    const cleanRequestedCode = (body.code ?? "").trim().toLowerCase().replace(/[^a-z0-9-]/g, "");
    const code =
      cleanRequestedCode.length >= 6 && cleanRequestedCode.length <= 32
        ? cleanRequestedCode
        : `br-${crypto.randomBytes(4).toString("hex")}`;

    const serialized = JSON.stringify(body.payload);
    const userId = user?.id ?? null;

    await sql`
      INSERT INTO shared_bills (code, user_id, bill_title, payload, updated_at)
      VALUES (${code}, ${userId}, ${billTitle}, ${serialized}::jsonb, NOW())
      ON CONFLICT (code)
      DO UPDATE SET
        bill_title = EXCLUDED.bill_title,
        payload = EXCLUDED.payload,
        updated_at = NOW()
    `;

    const origin = new URL(request.url).origin;
    return jsonOk(
      {
        code,
        url: `${origin}/bill/${code}`,
      },
      201
    );
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal membuat link tagihan.";
    return jsonError(message, 500);
  }
}
