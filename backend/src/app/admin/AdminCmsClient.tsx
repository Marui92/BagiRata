"use client";

import React, { useCallback, useEffect, useState } from "react";

interface AdminKpis {
  totalUsers: number;
  proUsers: number;
  suspendedUsers: number;
  pendingUpgrades: number;
  sharedBills: number;
  todayRequests: number;
  todayPromptTokens: number;
  todayCompletionTokens: number;
  todayTotalTokens: number;
  allTimeRequests: number;
  allTimeTotalTokens: number;
}

interface DailyTrendItem {
  usageDate: string;
  requests: number;
  promptTokens: number;
  completionTokens: number;
  totalTokens: number;
}

interface EndpointBreakdownItem {
  endpoint: string;
  provider: string;
  model: string;
  calls: number;
  promptTokens: number;
  completionTokens: number;
  totalTokens: number;
}

interface UsageLogItem {
  id: string;
  userEmail: string;
  userName: string;
  endpoint: string;
  provider: string;
  model: string;
  promptTokens: number;
  completionTokens: number;
  totalTokens: number;
  usageDate: string;
  createdAt: string;
}

interface SharedBillItem {
  code: string;
  billTitle: string;
  ownerEmail: string;
  updatedAt: string;
}

interface AdminUserRow {
  id: string;
  email: string;
  name: string;
  plan: string;
  dailyAiLimit: number;
  planExpiresAt: string | null;
  role: string;
  isActive: boolean;
  hasGoogle: boolean;
  todayRequests: number;
  todayTokens: number;
  totalRequests: number;
  totalTokens: number;
  createdAt: string;
}

interface AdminSubscriptionRow {
  id: string;
  userId: string;
  userEmail: string;
  userName: string;
  currentUserPlan: string;
  planCode: string;
  status: string;
  amountIdr: number;
  paymentMethod: string;
  voucherCode: string | null;
  referenceCode: string | null;
  startsAt: string | null;
  expiresAt: string | null;
  createdAt: string;
}

type TabKey = "overview" | "users" | "subscriptions" | "bills";

function fmtNum(n: number): string {
  return new Intl.NumberFormat("id-ID").format(n);
}

function fmtRp(n: number): string {
  return `Rp ${fmtNum(n)}`;
}

export default function AdminCmsClient({
  initialAuthenticated,
  initialAdminLabel,
}: {
  initialAuthenticated: boolean;
  initialAdminLabel: string;
}) {
  const [authenticated, setAuthenticated] = useState(initialAuthenticated);
  const [adminLabel, setAdminLabel] = useState(initialAdminLabel);
  const [loginMode, setLoginMode] = useState<"email" | "secret">("email");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [adminSecret, setAdminSecret] = useState("");
  const [loginError, setLoginError] = useState("");
  const [loading, setLoading] = useState(false);

  const [activeTab, setActiveTab] = useState<TabKey>("overview");
  const [toast, setToast] = useState("");

  // Overview state
  const [kpis, setKpis] = useState<AdminKpis | null>(null);
  const [dailyTrend, setDailyTrend] = useState<DailyTrendItem[]>([]);
  const [endpointBreakdown, setEndpointBreakdown] = useState<EndpointBreakdownItem[]>([]);
  const [recentLogs, setRecentLogs] = useState<UsageLogItem[]>([]);
  const [sharedBills, setSharedBills] = useState<SharedBillItem[]>([]);

  // Users state
  const [users, setUsers] = useState<AdminUserRow[]>([]);
  const [userSearch, setUserSearch] = useState("");
  const [userPlanFilter, setUserPlanFilter] = useState("all");

  // Subscriptions state
  const [subscriptions, setSubscriptions] = useState<AdminSubscriptionRow[]>([]);

  const showToast = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast((prev) => (prev === msg ? "" : prev)), 4000);
  };

  const loadAllData = useCallback(async () => {
    setLoading(true);
    try {
      const [ovRes, usersRes, subsRes] = await Promise.all([
        fetch("/api/admin/overview", { cache: "no-store" }),
        fetch(`/api/admin/users?q=${encodeURIComponent(userSearch)}&plan=${encodeURIComponent(userPlanFilter)}`, {
          cache: "no-store",
        }),
        fetch("/api/admin/subscriptions", { cache: "no-store" }),
      ]);

      if (ovRes.status === 401 || usersRes.status === 401) {
        setAuthenticated(false);
        return;
      }

      if (ovRes.ok) {
        const ov = await ovRes.json();
        setKpis(ov.kpis);
        setDailyTrend(ov.dailyTrend ?? []);
        setEndpointBreakdown(ov.endpointBreakdown ?? []);
        setRecentLogs(ov.recentLogs ?? []);
        setSharedBills(ov.recentSharedBills ?? []);
        if (ov.admin?.label) setAdminLabel(ov.admin.label);
      }
      if (usersRes.ok) {
        const u = await usersRes.json();
        setUsers(u.users ?? []);
      }
      if (subsRes.ok) {
        const s = await subsRes.json();
        setSubscriptions(s.subscriptions ?? []);
      }
    } finally {
      setLoading(false);
    }
  }, [userSearch, userPlanFilter]);

  useEffect(() => {
    if (authenticated) {
      loadAllData();
    }
  }, [authenticated, loadAllData]);

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoginError("");
    setLoading(true);
    try {
      const payload =
        loginMode === "secret" ? { adminSecret } : { email, password };
      const res = await fetch("/api/admin/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload),
      });
      const data = await res.json();
      if (!res.ok) {
        setLoginError(data.error || "Login admin gagal.");
      } else {
        setAuthenticated(true);
        setAdminLabel(data.admin?.label ?? "Admin");
        setPassword("");
        setAdminSecret("");
      }
    } catch {
      setLoginError("Gagal menghubungi server.");
    } finally {
      setLoading(false);
    }
  };

  const handleLogout = async () => {
    await fetch("/api/admin/logout", { method: "POST" });
    setAuthenticated(false);
  };

  const updateUser = async (id: string, body: Record<string, unknown>, successMsg: string) => {
    const res = await fetch(`/api/admin/users/${id}`, {
      method: "PATCH",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body),
    });
    const data = await res.json();
    if (!res.ok) {
      showToast(`Error: ${data.error || "Gagal update user"}`);
    } else {
      showToast(successMsg);
      loadAllData();
    }
  };

  const deleteUser = async (user: AdminUserRow) => {
    if (!window.confirm(`Hapus permanen user ${user.email} beserta seluruh data sync dan log-nya?`)) return;
    const res = await fetch(`/api/admin/users/${user.id}`, { method: "DELETE" });
    if (res.ok) {
      showToast(`User ${user.email} berhasil dihapus.`);
      loadAllData();
    }
  };

  const handleSubscriptionAction = async (id: string, action: "approve" | "reject" | "cancel") => {
    const res = await fetch(`/api/admin/subscriptions/${id}/action`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ action }),
    });
    const data = await res.json();
    if (!res.ok) {
      showToast(`Error: ${data.error || "Gagal memproses subscription"}`);
    } else {
      showToast(data.message || "Subscription diperbarui.");
      loadAllData();
    }
  };

  if (!authenticated) {
    return (
      <div
        style={{
          minHeight: "100vh",
          display: "flex",
          alignItems: "center",
          justifyContent: "center",
          padding: 20,
          background: "linear-gradient(135deg, #F0F9FF 0%, #F3F6FB 55%, #FFF7ED 100%)",
        }}
      >
        <div style={{ ...cardStyle, maxWidth: 420, width: "100%", padding: 28 }}>
          <div style={{ marginBottom: 18 }}>
            <div style={{ fontSize: 12, fontWeight: 700, color: "#0284C7", letterSpacing: 0.8 }}>
              BAGIRATA ADMIN CMS
            </div>
            <h1 style={{ margin: "6px 0 4px", fontSize: 24, color: "#0F172A" }}>Masuk Panel Admin</h1>
            <p style={{ margin: 0, fontSize: 13, color: "#64748B" }}>
              Kelola pengguna, pantau pemakaian token AI, dan approve langganan Pro.
            </p>
          </div>

          <div style={{ display: "flex", gap: 6, background: "#EEF4FA", padding: 4, borderRadius: 12, marginBottom: 16 }}>
            <button
              type="button"
              onClick={() => setLoginMode("email")}
              style={segmentBtn(loginMode === "email")}
            >
              Email Admin
            </button>
            <button
              type="button"
              onClick={() => setLoginMode("secret")}
              style={segmentBtn(loginMode === "secret")}
            >
              Admin Secret
            </button>
          </div>

          <form onSubmit={handleLogin} style={{ display: "grid", gap: 12 }}>
            {loginMode === "email" ? (
              <>
                <input
                  type="email"
                  required
                  placeholder="Email Admin (mis. risqigatez@gmail.com)"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  style={inputStyle}
                />
                <input
                  type="password"
                  required
                  placeholder="Password akun BagiRata Anda"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  style={inputStyle}
                />
              </>
            ) : (
              <input
                type="password"
                required
                placeholder="Masukkan ADMIN_SECRET dari Vercel"
                value={adminSecret}
                onChange={(e) => setAdminSecret(e.target.value)}
                style={inputStyle}
              />
            )}

            {loginError && (
              <div style={{ padding: 10, borderRadius: 10, background: "#FEE2E2", color: "#B91C1C", fontSize: 13 }}>
                {loginError}
              </div>
            )}

            <button type="submit" disabled={loading} style={primaryBtnStyle}>
              {loading ? "Memverifikasi..." : "Masuk ke CMS"}
            </button>
          </form>
        </div>
      </div>
    );
  }

  const maxTrendTokens = Math.max(1, ...dailyTrend.map((d) => d.totalTokens));

  return (
    <div style={{ minHeight: "100vh", background: "#F3F6FB", paddingBottom: 48 }}>
      {/* Top Navbar */}
      <header
        style={{
          background: "#FFFFFF",
          borderBottom: "1px solid #E2E8F0",
          position: "sticky",
          top: 0,
          zIndex: 20,
        }}
      >
        <div
          style={{
            maxWidth: 1180,
            margin: "0 auto",
            padding: "14px 20px",
            display: "flex",
            flexWrap: "wrap",
            gap: 12,
            alignItems: "center",
            justifyContent: "space-between",
          }}
        >
          <div>
            <strong style={{ fontSize: 18, color: "#0284C7" }}>BagiRata CMS</strong>
            <span style={{ marginLeft: 10, fontSize: 12, color: "#64748B" }}>{adminLabel}</span>
          </div>
          <div style={{ display: "flex", gap: 8, alignItems: "center", flexWrap: "wrap" }}>
            <button onClick={loadAllData} style={ghostBtnStyle}>
              {loading ? "Memuat..." : "Refresh"}
            </button>
            <button onClick={handleLogout} style={{ ...ghostBtnStyle, color: "#DC2626", borderColor: "#FECACA" }}>
              Keluar
            </button>
          </div>
        </div>
      </header>

      <main style={{ maxWidth: 1180, margin: "0 auto", padding: "20px" }}>
        {toast && (
          <div
            style={{
              marginBottom: 16,
              padding: "12px 16px",
              borderRadius: 12,
              background: "#DCFCE7",
              color: "#166534",
              fontWeight: 600,
              fontSize: 13,
            }}
          >
            {toast}
          </div>
        )}

        {/* Navigation Tabs */}
        <div style={{ display: "flex", gap: 8, flexWrap: "wrap", marginBottom: 20 }}>
          {(
            [
              ["overview", "Overview & Token AI"],
              ["users", `Manajemen User (${kpis?.totalUsers ?? users.length})`],
              ["subscriptions", `Langganan & Upgrade (${kpis?.pendingUpgrades ?? 0} pending)`],
              ["bills", `Shared Bills (${kpis?.sharedBills ?? sharedBills.length})`],
            ] as Array<[TabKey, string]>
          ).map(([key, label]) => (
            <button
              key={key}
              onClick={() => setActiveTab(key)}
              style={{
                padding: "10px 16px",
                borderRadius: 12,
                border: activeTab === key ? "1px solid #0284C7" : "1px solid #E2E8F0",
                background: activeTab === key ? "#0284C7" : "#FFFFFF",
                color: activeTab === key ? "#FFFFFF" : "#334155",
                fontWeight: 700,
                fontSize: 13,
                cursor: "pointer",
              }}
            >
              {label}
            </button>
          ))}
        </div>

        {/* TAB 1: OVERVIEW & TOKEN ANALYTICS */}
        {activeTab === "overview" && (
          <div style={{ display: "grid", gap: 18 }}>
            <div
              style={{
                display: "grid",
                gridTemplateColumns: "repeat(auto-fit, minmax(180px, 1fr))",
                gap: 12,
              }}
            >
              <KpiCard label="Total User" value={fmtNum(kpis?.totalUsers ?? 0)} sub={`${kpis?.proUsers ?? 0} Pro aktif`} accent="#0284C7" />
              <KpiCard label="Pending Upgrade" value={fmtNum(kpis?.pendingUpgrades ?? 0)} sub="Butuh verifikasi" accent="#F97316" />
              <KpiCard label="Request AI Hari Ini" value={fmtNum(kpis?.todayRequests ?? 0)} sub={`Total: ${fmtNum(kpis?.allTimeRequests ?? 0)}`} accent="#16A34A" />
              <KpiCard
                label="Token AI Hari Ini"
                value={fmtNum(kpis?.todayTotalTokens ?? 0)}
                sub={`In ${fmtNum(kpis?.todayPromptTokens ?? 0)} / Out ${fmtNum(kpis?.todayCompletionTokens ?? 0)}`}
                accent="#7C3AED"
              />
              <KpiCard label="Total Token All-Time" value={fmtNum(kpis?.allTimeTotalTokens ?? 0)} sub="OpenRouter & Gemini" accent="#0F172A" />
              <KpiCard label="Web Shared Bills" value={fmtNum(kpis?.sharedBills ?? 0)} sub="Link tagihan aktif" accent="#0D9488" />
            </div>

            {/* 14-Day Token Usage Bar Chart */}
            <div style={cardStyle}>
              <h2 style={sectionTitleStyle}>Tren Pemakaian Token AI (14 Hari Terakhir)</h2>
              {dailyTrend.length === 0 ? (
                <p style={{ color: "#64748B", fontSize: 13 }}>Belum ada data pemakaian AI.</p>
              ) : (
                <div style={{ display: "flex", alignItems: "flex-end", gap: 10, height: 180, paddingTop: 14, overflowX: "auto" }}>
                  {dailyTrend.map((d) => {
                    const pct = Math.max(6, Math.round((d.totalTokens / maxTrendTokens) * 100));
                    return (
                      <div
                        key={d.usageDate}
                        title={`${d.usageDate}: ${fmtNum(d.totalTokens)} token (${d.requests} req)`}
                        style={{ flex: "1 0 48px", display: "flex", flexDirection: "column", alignItems: "center", gap: 6 }}
                      >
                        <span style={{ fontSize: 10, fontWeight: 700, color: "#475569" }}>
                          {d.totalTokens >= 1000 ? `${(d.totalTokens / 1000).toFixed(1)}k` : d.totalTokens}
                        </span>
                        <div
                          style={{
                            width: "100%",
                            maxWidth: 36,
                            height: `${Math.round(pct * 1.25)}px`,
                            borderRadius: "8px 8px 4px 4px",
                            background: "linear-gradient(180deg, #0284C7 0%, #38BDF8 100%)",
                          }}
                        />
                        <span style={{ fontSize: 10, color: "#64748B" }}>{d.usageDate.slice(5)}</span>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>

            {/* Breakdown by Endpoint / Model */}
            <div style={cardStyle}>
              <h2 style={sectionTitleStyle}>Breakdown Token per Fitur &amp; Model</h2>
              <div style={{ overflowX: "auto" }}>
                <table style={tableStyle}>
                  <thead>
                    <tr>
                      <th style={thStyle}>Fitur / Endpoint</th>
                      <th style={thStyle}>Provider</th>
                      <th style={thStyle}>Model</th>
                      <th style={thStyle}>Panggilan</th>
                      <th style={thStyle}>Input Token</th>
                      <th style={thStyle}>Output Token</th>
                      <th style={thStyle}>Total Token</th>
                    </tr>
                  </thead>
                  <tbody>
                    {endpointBreakdown.length === 0 ? (
                      <tr>
                        <td colSpan={7} style={tdMutedStyle}>Belum ada panggilan AI tercatat.</td>
                      </tr>
                    ) : (
                      endpointBreakdown.map((row, idx) => (
                        <tr key={`${row.endpoint}-${row.model}-${idx}`}>
                          <td style={tdStyle}><strong>{row.endpoint}</strong></td>
                          <td style={tdStyle}>{row.provider}</td>
                          <td style={tdStyle}><code>{row.model}</code></td>
                          <td style={tdStyle}>{fmtNum(row.calls)}</td>
                          <td style={tdStyle}>{fmtNum(row.promptTokens)}</td>
                          <td style={tdStyle}>{fmtNum(row.completionTokens)}</td>
                          <td style={tdStyle}><strong>{fmtNum(row.totalTokens)}</strong></td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
            </div>

            {/* Recent AI Token Usage Logs */}
            <div style={cardStyle}>
              <h2 style={sectionTitleStyle}>Log Pemakaian Token AI Terbaru (50 Terakhir)</h2>
              <div style={{ overflowX: "auto" }}>
                <table style={tableStyle}>
                  <thead>
                    <tr>
                      <th style={thStyle}>Waktu</th>
                      <th style={thStyle}>User</th>
                      <th style={thStyle}>Fitur</th>
                      <th style={thStyle}>Model</th>
                      <th style={thStyle}>In / Out</th>
                      <th style={thStyle}>Total Token</th>
                    </tr>
                  </thead>
                  <tbody>
                    {recentLogs.length === 0 ? (
                      <tr>
                        <td colSpan={6} style={tdMutedStyle}>Belum ada log pemakaian token AI.</td>
                      </tr>
                    ) : (
                      recentLogs.map((log) => (
                        <tr key={log.id}>
                          <td style={tdStyle}>{log.createdAt.slice(0, 19).replace("T", " ")}</td>
                          <td style={tdStyle}>{log.userEmail}</td>
                          <td style={tdStyle}><span style={pillStyle("#E0F2FE", "#0369A1")}>{log.endpoint}</span></td>
                          <td style={tdStyle}><code style={{ fontSize: 11 }}>{log.model}</code></td>
                          <td style={tdStyle}>{fmtNum(log.promptTokens)} / {fmtNum(log.completionTokens)}</td>
                          <td style={tdStyle}><strong>{fmtNum(log.totalTokens)}</strong></td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        )}

        {/* TAB 2: USER MANAGEMENT */}
        {activeTab === "users" && (
          <div style={cardStyle}>
            <div style={{ display: "flex", gap: 10, flexWrap: "wrap", marginBottom: 16 }}>
              <input
                placeholder="Cari nama atau email user..."
                value={userSearch}
                onChange={(e) => setUserSearch(e.target.value)}
                style={{ ...inputStyle, flex: "1 1 240px" }}
              />
              <select
                value={userPlanFilter}
                onChange={(e) => setUserPlanFilter(e.target.value)}
                style={{ ...inputStyle, width: 150 }}
              >
                <option value="all">Semua Paket</option>
                <option value="free">Free</option>
                <option value="pro">Pro</option>
              </select>
              <button onClick={loadAllData} style={primaryBtnStyle}>Cari</button>
            </div>

            <div style={{ overflowX: "auto" }}>
              <table style={tableStyle}>
                <thead>
                  <tr>
                    <th style={thStyle}>User</th>
                    <th style={thStyle}>Plan &amp; Limit</th>
                    <th style={thStyle}>AI Hari Ini</th>
                    <th style={thStyle}>Total Token</th>
                    <th style={thStyle}>Status</th>
                    <th style={thStyle}>Aksi Cepat</th>
                  </tr>
                </thead>
                <tbody>
                  {users.length === 0 ? (
                    <tr>
                      <td colSpan={6} style={tdMutedStyle}>Belum ada user yang cocok.</td>
                    </tr>
                  ) : (
                    users.map((u) => (
                      <tr key={u.id}>
                        <td style={tdStyle}>
                          <strong>{u.name}</strong> {u.role === "admin" && <span style={pillStyle("#EDE9FE", "#6D28D9")}>ADMIN</span>}
                          <div style={{ fontSize: 12, color: "#64748B" }}>
                            {u.email} {u.hasGoogle ? "• Google" : ""}
                          </div>
                        </td>
                        <td style={tdStyle}>
                          <span style={pillStyle(u.plan === "pro" ? "#FFF4EC" : "#E0F2FE", u.plan === "pro" ? "#EA580C" : "#0369A1")}>
                            {u.plan.toUpperCase()} ({u.dailyAiLimit}/hari)
                          </span>
                          {u.planExpiresAt && (
                            <div style={{ fontSize: 11, color: "#64748B", marginTop: 4 }}>
                              Exp: {u.planExpiresAt.slice(0, 10)}
                            </div>
                          )}
                        </td>
                        <td style={tdStyle}>
                          {u.todayRequests} req
                          <div style={{ fontSize: 11, color: "#64748B" }}>{fmtNum(u.todayTokens)} tok</div>
                        </td>
                        <td style={tdStyle}>
                          <strong>{fmtNum(u.totalTokens)}</strong>
                          <div style={{ fontSize: 11, color: "#64748B" }}>{fmtNum(u.totalRequests)} req</div>
                        </td>
                        <td style={tdStyle}>
                          <span style={pillStyle(u.isActive ? "#DCFCE7" : "#FEE2E2", u.isActive ? "#15803D" : "#B91C1C")}>
                            {u.isActive ? "Aktif" : "Suspended"}
                          </span>
                        </td>
                        <td style={tdStyle}>
                          <div style={{ display: "flex", gap: 6, flexWrap: "wrap" }}>
                            <button
                              onClick={() => updateUser(u.id, { plan: "pro", dailyAiLimit: 300, extendDays: 30 }, `${u.email} diaktifkan Pro 30 hari.`)}
                              style={miniBtnStyle("#0284C7", "#FFFFFF")}
                            >
                              +Pro 30h
                            </button>
                            {u.plan === "pro" && (
                              <button
                                onClick={() => updateUser(u.id, { plan: "free", dailyAiLimit: 30 }, `${u.email} dikembalikan ke Free.`)}
                                style={miniBtnStyle("#F1F5F9", "#334155")}
                              >
                                Set Free
                              </button>
                            )}
                            <button
                              onClick={() => {
                                const raw = window.prompt(`Ubah limit AI harian untuk ${u.email}:`, String(u.dailyAiLimit));
                                const parsed = Number.parseInt(raw ?? "", 10);
                                if (Number.isFinite(parsed) && parsed > 0) {
                                  updateUser(u.id, { dailyAiLimit: parsed }, `Limit harian ${u.email} diubah jadi ${parsed}.`);
                                }
                              }}
                              style={miniBtnStyle("#EEF2FF", "#4338CA")}
                            >
                              Limit
                            </button>
                            <button
                              onClick={() =>
                                updateUser(
                                  u.id,
                                  { isActive: !u.isActive },
                                  u.isActive ? `${u.email} disuspend.` : `${u.email} diaktifkan kembali.`
                                )
                              }
                              style={miniBtnStyle(u.isActive ? "#FEF3C7" : "#DCFCE7", u.isActive ? "#B45309" : "#15803D")}
                            >
                              {u.isActive ? "Suspend" : "Aktifkan"}
                            </button>
                            <button onClick={() => deleteUser(u)} style={miniBtnStyle("#FEE2E2", "#B91C1C")}>
                              Hapus
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {/* TAB 3: SUBSCRIPTIONS */}
        {activeTab === "subscriptions" && (
          <div style={cardStyle}>
            <h2 style={sectionTitleStyle}>Permintaan Upgrade &amp; Riwayat Langganan BagiRata Pro</h2>
            <div style={{ overflowX: "auto" }}>
              <table style={tableStyle}>
                <thead>
                  <tr>
                    <th style={thStyle}>User</th>
                    <th style={thStyle}>Paket</th>
                    <th style={thStyle}>Ref / Voucher</th>
                    <th style={thStyle}>Nominal</th>
                    <th style={thStyle}>Status</th>
                    <th style={thStyle}>Masa Berlaku</th>
                    <th style={thStyle}>Aksi</th>
                  </tr>
                </thead>
                <tbody>
                  {subscriptions.length === 0 ? (
                    <tr>
                      <td colSpan={7} style={tdMutedStyle}>Belum ada data langganan atau permintaan upgrade.</td>
                    </tr>
                  ) : (
                    subscriptions.map((s) => (
                      <tr key={s.id} style={s.status === "pending" ? { background: "#FFFBEB" } : undefined}>
                        <td style={tdStyle}>
                          <strong>{s.userName}</strong>
                          <div style={{ fontSize: 12, color: "#64748B" }}>{s.userEmail}</div>
                        </td>
                        <td style={tdStyle}>
                          <strong>{s.planCode}</strong>
                          <div style={{ fontSize: 11, color: "#64748B" }}>{s.paymentMethod}</div>
                        </td>
                        <td style={tdStyle}>
                          <code>{s.referenceCode || "-"}</code>
                          {s.voucherCode && <div style={{ fontSize: 11, color: "#0284C7" }}>Voucher: {s.voucherCode}</div>}
                        </td>
                        <td style={tdStyle}>{s.amountIdr > 0 ? fmtRp(s.amountIdr) : "Gratis"}</td>
                        <td style={tdStyle}>
                          <span
                            style={pillStyle(
                              s.status === "active"
                                ? "#DCFCE7"
                                : s.status === "pending"
                                  ? "#FEF3C7"
                                  : "#F1F5F9",
                              s.status === "active"
                                ? "#15803D"
                                : s.status === "pending"
                                  ? "#B45309"
                                  : "#475569"
                            )}
                          >
                            {s.status.toUpperCase()}
                          </span>
                        </td>
                        <td style={tdStyle}>
                          {s.expiresAt ? s.expiresAt.slice(0, 10) : "-"}
                        </td>
                        <td style={tdStyle}>
                          <div style={{ display: "flex", gap: 6, flexWrap: "wrap" }}>
                            {s.status === "pending" && (
                              <>
                                <button
                                  onClick={() => handleSubscriptionAction(s.id, "approve")}
                                  style={miniBtnStyle("#16A34A", "#FFFFFF")}
                                >
                                  Approve &amp; Aktifkan
                                </button>
                                <button
                                  onClick={() => handleSubscriptionAction(s.id, "reject")}
                                  style={miniBtnStyle("#FEE2E2", "#B91C1C")}
                                >
                                  Tolak
                                </button>
                              </>
                            )}
                            {s.status === "active" && (
                              <button
                                onClick={() => handleSubscriptionAction(s.id, "cancel")}
                                style={miniBtnStyle("#FEE2E2", "#B91C1C")}
                              >
                                Batalkan
                              </button>
                            )}
                          </div>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {/* TAB 4: SHARED BILLS */}
        {activeTab === "bills" && (
          <div style={cardStyle}>
            <h2 style={sectionTitleStyle}>Link Web Tagihan Interaktif</h2>
            <div style={{ overflowX: "auto" }}>
              <table style={tableStyle}>
                <thead>
                  <tr>
                    <th style={thStyle}>Kode</th>
                    <th style={thStyle}>Judul Acara / Struk</th>
                    <th style={thStyle}>Pembuat</th>
                    <th style={thStyle}>Diperbarui</th>
                    <th style={thStyle}>Preview</th>
                  </tr>
                </thead>
                <tbody>
                  {sharedBills.length === 0 ? (
                    <tr>
                      <td colSpan={5} style={tdMutedStyle}>Belum ada link tagihan yang dibagikan.</td>
                    </tr>
                  ) : (
                    sharedBills.map((b) => (
                      <tr key={b.code}>
                        <td style={tdStyle}><code>{b.code}</code></td>
                        <td style={tdStyle}><strong>{b.billTitle}</strong></td>
                        <td style={tdStyle}>{b.ownerEmail}</td>
                        <td style={tdStyle}>{b.updatedAt.slice(0, 19).replace("T", " ")}</td>
                        <td style={tdStyle}>
                          <a href={`/bill/${b.code}`} target="_blank" rel="noreferrer" style={{ color: "#0284C7", fontWeight: 700 }}>
                            Buka Link →
                          </a>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </main>
    </div>
  );
}

function KpiCard({ label, value, sub, accent }: { label: string; value: string; sub: string; accent: string }) {
  return (
    <div style={{ ...cardStyle, padding: 16, borderTop: `3px solid ${accent}` }}>
      <div style={{ fontSize: 12, color: "#64748B", fontWeight: 600 }}>{label}</div>
      <div style={{ fontSize: 24, fontWeight: 800, color: "#0F172A", margin: "6px 0 4px" }}>{value}</div>
      <div style={{ fontSize: 11, color: "#64748B" }}>{sub}</div>
    </div>
  );
}

const cardStyle: React.CSSProperties = {
  background: "#FFFFFF",
  borderRadius: 20,
  padding: 20,
  boxShadow: "0 4px 20px rgba(15, 23, 42, 0.05)",
  border: "1px solid #E2E8F0",
};

const sectionTitleStyle: React.CSSProperties = {
  margin: "0 0 14px",
  fontSize: 16,
  fontWeight: 800,
  color: "#0F172A",
};

const inputStyle: React.CSSProperties = {
  padding: "11px 14px",
  borderRadius: 12,
  border: "1px solid #CBD5E1",
  fontSize: 14,
  outline: "none",
  width: "100%",
  boxSizing: "border-box",
};

const primaryBtnStyle: React.CSSProperties = {
  padding: "11px 18px",
  borderRadius: 12,
  border: "none",
  background: "linear-gradient(90deg, #0369A1 0%, #0284C7 100%)",
  color: "#FFFFFF",
  fontWeight: 700,
  fontSize: 14,
  cursor: "pointer",
};

const ghostBtnStyle: React.CSSProperties = {
  padding: "8px 14px",
  borderRadius: 10,
  border: "1px solid #CBD5E1",
  background: "#FFFFFF",
  color: "#334155",
  fontWeight: 600,
  fontSize: 13,
  cursor: "pointer",
};

function segmentBtn(active: boolean): React.CSSProperties {
  return {
    flex: 1,
    padding: "9px 10px",
    borderRadius: 9,
    border: "none",
    background: active ? "#FFFFFF" : "transparent",
    color: active ? "#0284C7" : "#64748B",
    fontWeight: 700,
    fontSize: 13,
    cursor: "pointer",
    boxShadow: active ? "0 2px 6px rgba(15,23,42,0.08)" : "none",
  };
}

function pillStyle(bg: string, color: string): React.CSSProperties {
  return {
    display: "inline-block",
    padding: "3px 9px",
    borderRadius: 999,
    background: bg,
    color,
    fontSize: 11,
    fontWeight: 700,
  };
}

function miniBtnStyle(bg: string, color: string): React.CSSProperties {
  return {
    padding: "5px 10px",
    borderRadius: 8,
    border: "none",
    background: bg,
    color,
    fontSize: 11,
    fontWeight: 700,
    cursor: "pointer",
  };
}

const tableStyle: React.CSSProperties = {
  width: "100%",
  borderCollapse: "collapse",
  fontSize: 13,
};

const thStyle: React.CSSProperties = {
  textAlign: "left",
  padding: "10px 10px",
  borderBottom: "1px solid #E2E8F0",
  color: "#64748B",
  fontSize: 12,
  fontWeight: 700,
  whiteSpace: "nowrap",
};

const tdStyle: React.CSSProperties = {
  padding: "11px 10px",
  borderBottom: "1px solid #F1F5F9",
  color: "#0F172A",
  verticalAlign: "top",
};

const tdMutedStyle: React.CSSProperties = {
  padding: 20,
  textAlign: "center",
  color: "#64748B",
};
