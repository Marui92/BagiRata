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
    const body = (await request.json()) as { imageBase64?: string; mimeType?: string };
    const imageBase64 = (body.imageBase64 ?? "").trim();
    if (!imageBase64) {
      return jsonError("Data gambar struk (imageBase64) wajib dikirim.", 400);
    }

    const quotaCheck = await consumeAiQuota(user, "scan-receipt");
    if (!quotaCheck.allowed) {
      return jsonError(
        `Kuota AI harian (${quotaCheck.quota.limit}/hari) sudah habis. Upgrade ke BagiRata Pro untuk hingga 500 request/hari atau coba gratis 7 hari!`,
        429,
        { code: "QUOTA_EXCEEDED", quota: quotaCheck.quota }
      );
    }

    const prompt = [
      "Kamu adalah pembaca struk belanja/restoran Indonesia.",
      "Ekstrak semua item pesanan, jumlah (qty), harga total per baris item (dalam Rupiah integer tanpa titik/koma), nama restoran/merchant, pajak (tax/PB1/PPN), service charge, dan diskon.",
      "Perhatikan format struk 2 baris (mis. baris 1 nama menu, baris 2 '1x @70.000   70.000') -> harga item adalah total per item di sebelah kanan (70000), bukan harga satuan.",
      "Jangan masukkan Subtotal, Total, Tunai, Kembalian, atau QRIS sebagai item.",
      'Kembalikan HANYA objek JSON valid dengan format: {"merchant": "", "items": [{"name": "nama menu", "quantity": 1, "total_price": 25000}], "tax": 0, "service": 0, "discount": 0}',
    ].join("\n");

    const aiResult = await callServerAiJson<Record<string, unknown>>({
      prompt,
      imageBase64,
      imageMimeType: body.mimeType || "image/jpeg",
      temperature: 0,
    });

    await recordAiTokenUsage({
      userId: user.id,
      endpoint: "scan-receipt",
      provider: aiResult.provider,
      model: aiResult.model,
      usage: aiResult.usage,
    });

    return jsonOk({ ...aiResult.data, quota: quotaCheck.quota });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memproses struk di server.";
    return jsonError(message, 502);
  }
}
