import { getActiveServerAiInfo } from "@/lib/ai";
import { isDatabaseConfigured } from "@/lib/db";
import { corsPreflight, jsonOk } from "@/lib/http";

export const dynamic = "force-dynamic";

export async function OPTIONS() {
  return corsPreflight();
}

export async function GET() {
  const ai = getActiveServerAiInfo();
  return jsonOk({
    status: "ok",
    service: "bagirata-backend",
    databaseConfigured: isDatabaseConfigured(),
    aiConfigured: ai.ready,
    aiProvider: ai.provider,
    aiModel: ai.model,
    googleAuthConfigured: Boolean(process.env.GOOGLE_CLIENT_ID?.trim()),
    timestamp: new Date().toISOString(),
  });
}
