import { getActiveServerAiInfo } from "@/lib/ai";
import { isDatabaseConfigured } from "@/lib/db";

export const dynamic = "force-dynamic";

export default function HomePage() {
  const dbReady = isDatabaseConfigured();
  const aiInfo = getActiveServerAiInfo();
  const googleReady = Boolean(process.env.GOOGLE_CLIENT_ID?.trim());

  return (
    <main
      style={{
        minHeight: "100vh",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        padding: "32px 20px",
        background:
          "radial-gradient(600px circle at 85% 12%, rgba(56,189,248,0.18), transparent 60%), radial-gradient(500px circle at 10% 85%, rgba(249,115,22,0.14), transparent 60%), #f4f7fb",
      }}
    >
      <div className="cms-card" style={{ maxWidth: 620, width: "100%", padding: 32, boxShadow: "var(--shadow-lg)" }}>
        <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, marginBottom: 20 }}>
          <img src="/bagirata-logo.png" alt="BagiRata" style={{ height: 44, objectFit: "contain" }} />
          <span className="badge" style={{ background: "#dcfce7", color: "#15803d" }}>
            ● Production sin1
          </span>
        </div>

        <h1 style={{ margin: "0 0 8px", fontSize: 22, fontWeight: 800 }}>BagiRata Cloud Backend</h1>
        <p style={{ margin: "0 0 22px", color: "var(--text-muted)", fontSize: 14, lineHeight: 1.6 }}>
          Layanan Autentikasi, Cloud Sync, Web Bill Interaktif, AI Proxy berkuota, dan Admin CMS untuk aplikasi BagiRata.
        </p>

        <div style={{ display: "grid", gap: 10 }}>
          <StatusRow label="Neon Postgres Database" ok={dbReady} detail={dbReady ? "Terhubung" : "DATABASE_URL belum diatur"} />
          <StatusRow
            label="AI Proxy (OpenRouter / Gemini)"
            ok={aiInfo.ready}
            detail={aiInfo.ready ? `${aiInfo.provider} • ${aiInfo.model}` : "API Key server belum diatur"}
          />
          <StatusRow
            label="Google Sign-In Verification"
            ok={googleReady}
            detail={googleReady ? "GOOGLE_CLIENT_ID aktif" : "Belum dikonfigurasi"}
          />
        </div>

        <div
          style={{
            marginTop: 24,
            paddingTop: 18,
            borderTop: "1px solid var(--border)",
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
            flexWrap: "wrap",
            gap: 12,
          }}
        >
          <a href="/api/health" style={{ fontSize: 13, color: "var(--text-muted)", textDecoration: "none" }}>
            Health JSON: <code>/api/health</code>
          </a>
          <a href="/admin" className="btn-primary" style={{ height: 42, textDecoration: "none" }}>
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
        gap: 12,
        padding: "13px 16px",
        borderRadius: 14,
        background: ok ? "#f0fdf4" : "#fffbeb",
        border: `1px solid ${ok ? "#bbf7d0" : "#fde68a"}`,
      }}
    >
      <strong style={{ fontSize: 13.5, color: "#0f172a" }}>{label}</strong>
      <span style={{ fontSize: 12.5, color: ok ? "#15803d" : "#b45309", fontWeight: 700 }}>{detail}</span>
    </div>
  );
}
