import { requireAuthUser } from "@/lib/auth";
import { corsPreflight, jsonError, jsonOk } from "@/lib/http";
import { getUserQuota } from "@/lib/quota";
import { getSubscriptionOverview } from "@/lib/subscription";

export const dynamic = "force-dynamic";

export async function OPTIONS() {
  return corsPreflight();
}

export async function GET(request: Request) {
  const user = await requireAuthUser(request);
  if (!user) return jsonError("Silakan login untuk melihat paket langganan.", 401);

  try {
    const overview = await getSubscriptionOverview(user);
    const quota = await getUserQuota(overview.user);
    return jsonOk({
      ...overview,
      quota,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat informasi langganan.";
    return jsonError(message, 500);
  }
}
