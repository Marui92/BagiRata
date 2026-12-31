import { getActiveServerAiInfo } from "@/lib/ai";
import { isDatabaseConfigured } from "@/lib/db";

export const dynamic = "force-dynamic";

export default function HomePage() {
  const dbReady = isDatabaseConfigured();
  const aiInfo = getActiveServerAiInfo();
  const googleReady = Boolean(process.env.GOOGLE_CLIENT_ID?.trim());

  return (
    <main style={{ maxWidth: 680, margin: "56px auto", padding: "0 20px" }}>
      <div
        style={{
          background: "#FFFFFF",
          borderRadius: 24,
          padding: 32,
          boxShadow: "0 8px 30px rgba(15, 23, 42, 0.08)",
        }}
      >
        <h1 style={{ margin: "0 0 8px", fontSize: 28, color: "#0284C7" }}>
          BagiRata Cloud Backend
        </h1>
        <p style={{ margin: "0 0 24px", color: "#475569", lineHeight: 1.6 }}>
          API Autentikasi, Cloud Sync, dan AI Proxy untuk aplikasi split bill BagiRata (Android &amp; iOS).
        </p>

        <div style={{ display: "grid", gap: 12 }}>
          <StatusRow label="Neon Postgres Database" ok={dbReady} detail={dbReady ? "Terhubung" : "DATABASE_URL belum diatur"} />
          <StatusRow
            label="AI Proxy (OpenRouter / Gemini)"
            ok={aiInfo.ready}
            detail={aiInfo.ready ? `${aiInfo.provider} (${aiInfo.model})` : "API Key server belum diatur"}
          />
          <StatusRow
            label="Google Sign-In Verification"
            ok={googleReady}
            detail={googleReady ? "GOOGLE_CLIENT_ID aktif" : "Opsional — belum diatur"}
          />
        </div>

        <div style={{ marginTop: 24, display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: 12 }}>
          <span style={{ fontSize: 13, color: "#64748B" }}>
            Health endpoint: <code>/api/health</code>
          </span>
          <a
            href="/admin"
            style={{
              display: "inline-block",
              padding: "9px 16px",
              borderRadius: 12,
              background: "#0284C7",
              color: "#FFFFFF",
              fontWeight: 700,
              fontSize: 13,
              textDecoration: "none",
            }}
          >
            Buka Admin CMS →
          </a>
        </div>
      </div>
    </main>
  );
}

function StatusRow({ label, ok, detail }: { label: string; ok: boolean; detail: string }) {
  return (
    <div
      style={{
        display: "flex",
        justifyContent: "space-between",
        alignItems: "center",
        padding: "12px 16px",
        borderRadius: 14,
        background: ok ? "#ECFDF5" : "#FFFBEB",
        border: `1px solid ${ok ? "#A7F3D0" : "#FDE68A"}`,
      }}
    >
      <strong style={{ fontSize: 14 }}>{label}</strong>
      <span style={{ fontSize: 13, color: ok ? "#047857" : "#B45309", fontWeight: 600 }}>
        {detail}
      </span>
    </div>
  );
}
