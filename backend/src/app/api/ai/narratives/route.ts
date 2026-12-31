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
      billTitle?: string;
      people?: unknown[];
    };
    if (!Array.isArray(body.people) || body.people.length === 0) {
      return jsonError("people wajib diisi.", 400);
    }

    const quotaCheck = await consumeAiQuota(user, "narratives");
    if (!quotaCheck.allowed) {
      return jsonError(
        `Kuota AI harian (${quotaCheck.quota.limit}/hari) sudah habis. Upgrade ke BagiRata Pro untuk kuota lebih besar.`,
        429,
        { code: "QUOTA_EXCEEDED", quota: quotaCheck.quota }
      );
    }

    const billTitle = (body.billTitle ?? "").trim() || "acara makan bareng";
    const prompt = [
      "Kamu adalah asisten ramah di aplikasi split bill Indonesia bernama BagiRata.",
      `Buat catatan personal singkat (1-2 kalimat, maks 220 karakter) dalam Bahasa Indonesia santai untuk tiap orang berdasarkan menu yang mereka pesan di "${billTitle}".`,
      "Ikuti `style` masing-masing orang:",
      "- HEALTH: tips kesehatan praktis & ramah sesuai menu.",
      "- CALORIES: perkiraan kisaran kalori wajar berdasarkan menu & porsinya + 1 saran aktivitas ringan.",
      "- FUN: komentar ringan, hangat, dan lucu/roasting tipis yang sopan terkait menunya.",
      "Boleh pakai 1-2 emoji natural. Jangan ulangi harga atau total tagihan.",
      'Kembalikan HANYA objek JSON valid: {"notes": [{"person_id": "id", "note": "catatan singkat"}]}',
      "",
      `Data peserta:\n${JSON.stringify(body.people)}`,
    ].join("\n");

    const aiResult = await callServerAiJson<Record<string, unknown>>({
      prompt,
      temperature: 0.7,
    });

    await recordAiTokenUsage({
      userId: user.id,
      endpoint: "narratives",
      provider: aiResult.provider,
      model: aiResult.model,
      usage: aiResult.usage,
    });

    return jsonOk({ ...aiResult.data, quota: quotaCheck.quota });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal membuat catatan WA di server.";
    return jsonError(message, 502);
  }
}
