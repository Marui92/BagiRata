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
      audioBase64?: string;
      format?: string;
      knownPersonNames?: string[];
    };
    const audioBase64 = (body.audioBase64 ?? "").trim();
    if (!audioBase64) {
      return jsonError("Data audio (audioBase64) wajib dikirim.", 400);
    }

    const quotaCheck = await consumeAiQuota(user, "extract-audio");
    if (!quotaCheck.allowed) {
      return jsonError(
        `Kuota AI harian (${quotaCheck.quota.limit}/hari) sudah habis. Upgrade ke BagiRata Pro untuk hingga 500 request/hari atau coba gratis 7 hari!`,
        429,
        { code: "QUOTA_EXCEEDED", quota: quotaCheck.quota }
      );
    }

    const knownNames = Array.isArray(body.knownPersonNames)
      ? body.knownPersonNames.map((n) => String(n).trim()).filter(Boolean)
      : [];

    const knownNamesSection =
      knownNames.length > 0
        ? `Daftar peserta yang SUDAH terdaftar di sesi ini: ${knownNames.join(", ")}. Jika nama yang diucapkan terdengar mirip/ejaan lain dari salah satu nama di daftar, gunakan nama PERSIS dari daftar. Jika jelas nama orang lain yang belum ada di daftar, tuliskan persis sesuai audio.`
        : "Belum ada peserta terdaftar. Tuliskan nama setiap orang PERSIS seperti yang terdengar di audio (tanpa panggilan Mas/Mbak/Kak/Pak/Bu).";

    const prompt = [
      "Kamu adalah asisten pencatat pesanan makan bareng di restoran Indonesia.",
      "Dengarkan rekaman audio ini dengan teliti, transkripsikan secara akurat kata demi kata ke `transcript`, lalu ekstrak setiap pesanan makanan/minuman beserta nama pemesannya ke `orders`.",
      knownNamesSection,
      "ATURAN WAJIB:",
      "1. DILARANG KERAS mengarang, menebak, atau memakai nama contoh fiktif jika tidak benar-benar diucapkan di audio.",
      "2. Jika audio tidak menyebutkan nama pemesan untuk suatu menu, isi `person_names` dengan array kosong `[]`.",
      "3. Hapus kata sapaan (Mas, Mbak, Kak, Pak, Bu, Si) dari `person_names`.",
      "4. Jika 1 menu dipesan patungan/sharing oleh beberapa orang, set `is_shared = true` dan masukkan semua nama pemesannya.",
      "5. Jika seseorang memesan lebih dari 1 porsi untuk dirinya sendiri, set `quantity` sesuai jumlahnya dan `is_shared = false`.",
      'Kembalikan HANYA objek JSON valid dengan format: {"transcript": "", "orders": [{"item_name": "", "quantity": 1, "person_names": [""], "is_shared": false}]}',
    ].join("\n");

    const aiResult = await callServerAiJson<Record<string, unknown>>({
      prompt,
      audioBase64,
      audioFormat: body.format || "m4a",
      temperature: 0,
    });

    await recordAiTokenUsage({
      userId: user.id,
      endpoint: "extract-audio",
      provider: aiResult.provider,
      model: aiResult.model,
      usage: aiResult.usage,
    });

    return jsonOk({ ...aiResult.data, quota: quotaCheck.quota });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memproses audio di server.";
    return jsonError(message, 502);
  }
}
