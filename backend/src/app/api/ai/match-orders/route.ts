import { callServerAiJson, getActiveServerAiInfo } from "@/lib/ai";
import { requireAuthUser } from "@/lib/auth";
import { corsPreflight, jsonError, jsonOk } from "@/lib/http";
import { consumeAiQuota, recordAiTokenUsage } from "@/lib/quota";

export const maxDuration = 60;

export async function OPTIONS() {
  return corsPreflight();
}

export async function POST(request: Request) {
  const user = await requireAuthUser(request);
  if (!user) return jsonError("Silakan login untuk menggunakan BagiRata Cloud AI.", 401);

  if (!getActiveServerAiInfo().ready) {
    return jsonError("AI server belum dikonfigurasi oleh admin.", 503);
  }

  try {
    const body = (await request.json()) as {
      receiptItems?: unknown[];
      bookedOrders?: unknown[];
    };
    if (!Array.isArray(body.receiptItems) || !Array.isArray(body.bookedOrders)) {
      return jsonError("receiptItems dan bookedOrders wajib berupa array.", 400);
    }

    const quotaCheck = await consumeAiQuota(user, "match-orders");
    if (!quotaCheck.allowed) {
      return jsonError(
        `Kuota AI harian (${quotaCheck.quota.limit}/hari) sudah habis. Upgrade ke BagiRata Pro untuk kuota lebih besar.`,
        429,
        { code: "QUOTA_EXCEEDED", quota: quotaCheck.quota }
      );
    }

    const prompt = [
      "Kamu adalah sistem pencocokan menu struk restoran Indonesia dengan catatan pesanan (Order Book) dari rekaman audio.",
      "Cocokkan setiap item di `receipt_items` (pakai `bill_index`) dengan pesanan di `booked_orders`.",
      'Nama di struk sering disingkat POS (mis. "NSI GRG SPCL" = "Nasi Goreng", "ICED TEA SWT" = "Es Teh Manis").',
      "Setiap allocation memiliki `person_ids` (HARUS persis ID dari `booked_orders`), `quantity`, dan `is_shared`.",
      'Kembalikan HANYA objek JSON valid dengan format: {"matches": [{"bill_index": 0, "allocations": [{"person_ids": ["id_1"], "quantity": 1, "is_shared": false}]}]}',
      "",
      `receipt_items:\n${JSON.stringify(body.receiptItems)}`,
      "",
      `booked_orders:\n${JSON.stringify(body.bookedOrders)}`,
    ].join("\n");

    const aiResult = await callServerAiJson<Record<string, unknown>>({
      prompt,
      temperature: 0,
    });

    await recordAiTokenUsage({
      userId: user.id,
      endpoint: "match-orders",
      provider: aiResult.provider,
      model: aiResult.model,
      usage: aiResult.usage,
    });

    return jsonOk({ ...aiResult.data, quota: quotaCheck.quota });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal mencocokkan pesanan di server.";
    return jsonError(message, 502);
  }
}
