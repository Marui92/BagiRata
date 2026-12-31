import { requireAuthUser } from "@/lib/auth";
import { corsPreflight, jsonError, jsonOk } from "@/lib/http";
import { getUserQuota } from "@/lib/quota";

export const dynamic = "force-dynamic";

export async function OPTIONS() {
  return corsPreflight();
}

export async function GET(request: Request) {
  const user = await requireAuthUser(request);
  if (!user) {
    return jsonError("Sesi login tidak valid atau sudah berakhir. Silakan masuk ulang.", 401);
  }
  const quota = await getUserQuota(user);
  return jsonOk({ user, quota });
}
