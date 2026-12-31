"use client";

import React, { useCallback, useEffect, useMemo, useState } from "react";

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
  return new Intl.NumberFormat("id-ID").format(Math.max(0, Math.round(n)));
}

function fmtCompact(n: number): string {
  if (n >= 1_000_000) return `${(n / 1_000_000).toFixed(1)}M`;
  if (n >= 1_000) return `${(n / 1_000).toFixed(1)}k`;
  return String(n);
}

function fmtRp(n: number): string {
  return `Rp ${fmtNum(n)}`;
}

function avatarColor(seed: string): string {
  const palette = ["#0284c7", "#f97316", "#16a34a", "#7c3aed", "#0d9488", "#e11d48"];
  let h = 0;
  for (let i = 0; i < seed.length; i++) h = (h * 31 + seed.charCodeAt(i)) | 0;
  return palette[Math.abs(h) % palette.length];
}

function endpointBadgeColors(endpoint: string): { bg: string; color: string } {
  switch (endpoint) {
    case "scan-receipt":
      return { bg: "#e0f2fe", color: "#0369a1" };
    case "extract-audio":
      return { bg: "#fff4ec", color: "#ea580c" };
    case "match-orders":
      return { bg: "#ede9fe", color: "#6d28d9" };
    case "narratives":
      return { bg: "#dcfce7", color: "#15803d" };
    default:
      return { bg: "#f1f5f9", color: "#475569" };
  }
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
  const [showPassword, setShowPassword] = useState(false);
  const [adminSecret, setAdminSecret] = useState("");
  const [loginError, setLoginError] = useState("");
  const [loading, setLoading] = useState(false);

  const [activeTab, setActiveTab] = useState<TabKey>("overview");
  const [chartMetric, setChartMetric] = useState<"tokens" | "requests">("tokens");
  const [hoveredDay, setHoveredDay] = useState<DailyTrendItem | null>(null);
  const [toast, setToast] = useState<{ text: string; isError?: boolean } | null>(null);

  // Overview state
  const [todayLabel, setTodayLabel] = useState("");
  const [kpis, setKpis] = useState<AdminKpis | null>(null);
  const [dailyTrend, setDailyTrend] = useState<DailyTrendItem[]>([]);
  const [endpointBreakdown, setEndpointBreakdown] = useState<EndpointBreakdownItem[]>([]);
  const [recentLogs, setRecentLogs] = useState<UsageLogItem[]>([]);
  const [sharedBills, setSharedBills] = useState<SharedBillItem[]>([]);

  // Users state
  const [users, setUsers] = useState<AdminUserRow[]>([]);
  const [userSearch, setUserSearch] = useState("");
  const [userPlanFilter, setUserPlanFilter] = useState("all");
  const [editingUser, setEditingUser] = useState<AdminUserRow | null>(null);
  const [editPlan, setEditPlan] = useState<"free" | "pro">("free");
  const [editLimit, setEditLimit] = useState("30");
  const [editExtendDays, setEditExtendDays] = useState("0");
  const [deletingUser, setDeletingUser] = useState<AdminUserRow | null>(null);

  // Subscriptions state
  const [subscriptions, setSubscriptions] = useState<AdminSubscriptionRow[]>([]);

  const showToast = (text: string, isError = false) => {
    setToast({ text, isError });
    setTimeout(() => setToast((prev) => (prev?.text === text ? null : prev)), 4000);
  };

  const loadAllData = useCallback(async () => {
    setLoading(true);
    try {
      const [ovRes, usersRes, subsRes] = await Promise.all([
        fetch("/api/admin/overview", { cache: "no-store" }),
        fetch(
          `/api/admin/users?q=${encodeURIComponent(userSearch)}&plan=${encodeURIComponent(userPlanFilter)}`,
          { cache: "no-store" }
        ),
        fetch("/api/admin/subscriptions", { cache: "no-store" }),
      ]);

      if (ovRes.status === 401 || usersRes.status === 401) {
        setAuthenticated(false);
        return;
      }

      if (ovRes.ok) {
        const ov = await ovRes.json();
        setKpis(ov.kpis);
        setTodayLabel(ov.today ?? "");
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

  const topTokenUsers = useMemo(() => {
    return [...users].sort((a, b) => b.totalTokens - a.totalTokens).slice(0, 5);
  }, [users]);

  const pendingSubscriptions = useMemo(
    () => subscriptions.filter((s) => s.status === "pending"),
    [subscriptions]
  );

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoginError("");
    setLoading(true);
    try {
      const payload = loginMode === "secret" ? { adminSecret } : { email, password };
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
      setLoginError("Gagal menghubungi server. Coba lagi.");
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
      showToast(data.error || "Gagal memperbarui user", true);
    } else {
      showToast(successMsg);
      loadAllData();
    }
  };

  const confirmDeleteUser = async () => {
    if (!deletingUser) return;
    const target = deletingUser;
    setDeletingUser(null);
    const res = await fetch(`/api/admin/users/${target.id}`, { method: "DELETE" });
    if (res.ok) {
      showToast(`User ${target.email} dihapus permanen.`);
      loadAllData();
    } else {
      showToast("Gagal menghapus user.", true);
    }
  };

  const openEditUserModal = (user: AdminUserRow) => {
    setEditingUser(user);
    setEditPlan(user.plan === "pro" ? "pro" : "free");
    setEditLimit(String(user.dailyAiLimit));
    setEditExtendDays("0");
  };

  const submitEditUserModal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingUser) return;
    const parsedLimit = Math.max(1, Number.parseInt(editLimit, 10) || 30);
    const parsedDays = Math.max(0, Number.parseInt(editExtendDays, 10) || 0);
    const target = editingUser;
    setEditingUser(null);
    await updateUser(
      target.id,
      {
        plan: editPlan,
        dailyAiLimit: parsedLimit,
        ...(parsedDays > 0 && editPlan === "pro" ? { extendDays: parsedDays } : {}),
      },
      `Pengaturan akun ${target.email} diperbarui.`
    );
  };

  const handleSubscriptionAction = async (id: string, action: "approve" | "reject" | "cancel") => {
    const res = await fetch(`/api/admin/subscriptions/${id}/action`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ action }),
    });
    const data = await res.json();
    if (!res.ok) {
      showToast(data.error || "Gagal memproses subscription", true);
    } else {
      showToast(data.message || "Langganan diperbarui.");
      loadAllData();
    }
  };

  // ==================== LOGIN SCREEN ====================
  if (!authenticated) {
    return (
      <div className="login-shell">
        {/* Left Brand Showcase */}
        <section className="login-showcase">
          <div className="login-showcase-inner">
            <div style={{ display: "grid", gap: 18 }}>
              <div style={{ display: "flex", alignItems: "center", gap: 12 }}>
                <img
                  src="/bagirata-mark.png"
                  alt="BagiRata"
                  style={{ width: 42, height: 42, objectFit: "contain" }}
                />
                <div>
                  <div style={{ fontSize: 20, fontWeight: 800, letterSpacing: "-0.02em" }}>BagiRata</div>
                  <div style={{ fontSize: 12, color: "#94a3b8" }}>Cloud Console &amp; Telemetry</div>
                </div>
              </div>

              <div className="login-brand-pill">
                <span style={{ width: 7, height: 7, borderRadius: 99, background: "#38bdf8" }} />
                ADMIN CMS • PRODUCTION SIN1
              </div>

              <h1
                style={{
                  margin: "4px 0 0",
                  fontSize: "clamp(28px, 3.2vw, 40px)",
                  fontWeight: 800,
                  lineHeight: 1.15,
                  letterSpacing: "-0.03em",
                  maxWidth: 460,
                }}
              >
                Kendalikan User, Token AI, dan Langganan Pro dalam Satu Layar.
              </h1>

              <p style={{ margin: 0, color: "#cbd5e1", fontSize: 14.5, lineHeight: 1.65, maxWidth: 460 }}>
                Pantau pemakaian token OpenRouter &amp; Gemini secara real-time, kelola kuota harian pengguna, dan setujui upgrade BagiRata Pro dengan 1 klik.
              </p>
            </div>

            <div className="login-feature-list">
              <div className="login-feature-card">
                <div className="login-feature-icon" style={{ background: "rgba(56,189,248,0.18)", color: "#38bdf8" }}>
                  <IconChart />
                </div>
                <div>
                  <div style={{ fontWeight: 700, fontSize: 14 }}>Real-Time AI Token Analytics</div>
                  <div style={{ fontSize: 12.5, color: "#94a3b8", marginTop: 2 }}>
                    Lacak Input, Output, &amp; Total Token per fitur (Scan Struk, Audio, Mapping, Catatan WA).
                  </div>
                </div>
              </div>

              <div className="login-feature-card">
                <div className="login-feature-icon" style={{ background: "rgba(249,115,22,0.2)", color: "#fb923c" }}>
                  <IconCrown />
                </div>
                <div>
                  <div style={{ fontWeight: 700, fontSize: 14 }}>Manajemen Subscription &amp; Voucher</div>
                  <div style={{ fontSize: 12.5, color: "#94a3b8", marginTop: 2 }}>
                    Approve kode referensi BRP-XXXXXX secara instan dan atur masa aktif Pro otomatis.
                  </div>
                </div>
              </div>

              <div className="login-feature-card">
                <div className="login-feature-icon" style={{ background: "rgba(34,197,94,0.18)", color: "#4ade80" }}>
                  <IconUsers />
                </div>
                <div>
                  <div style={{ fontWeight: 700, fontSize: 14 }}>Kontrol Penuh Pengguna &amp; Kuota</div>
                  <div style={{ fontSize: 12.5, color: "#94a3b8", marginTop: 2 }}>
                    Ubah kuota harian per user, grant Pro 30 hari, atau suspend akun bermasalah.
                  </div>
                </div>
              </div>
            </div>

            <div style={{ fontSize: 12, color: "#64748b" }}>
              © 2026 BagiRata Cloud • Powered by Vercel &amp; Neon Postgres
            </div>
          </div>
        </section>

        {/* Right Auth Panel */}
        <section className="login-form-panel">
          <div className="login-card">
            <div style={{ textAlign: "center", marginBottom: 24 }}>
              <img
                src="/bagirata-logo.png"
                alt="BagiRata"
                style={{ height: 42, objectFit: "contain", marginBottom: 14 }}
              />
              <h2 style={{ margin: "0 0 6px", fontSize: 22, fontWeight: 800, letterSpacing: "-0.02em" }}>
                Masuk Admin Console
              </h2>
              <p style={{ margin: 0, fontSize: 13, color: "var(--text-muted)" }}>
                Gunakan akun email admin atau Admin Secret key Anda
              </p>
            </div>

            <div className="seg-track" style={{ marginBottom: 20 }}>
              <button
                type="button"
                onClick={() => {
                  setLoginMode("email");
                  setLoginError("");
                }}
                className={`seg-btn ${loginMode === "email" ? "active" : ""}`}
              >
                Email Admin
              </button>
              <button
                type="button"
                onClick={() => {
                  setLoginMode("secret");
                  setLoginError("");
                }}
                className={`seg-btn ${loginMode === "secret" ? "active" : ""}`}
              >
                Admin Secret
              </button>
            </div>

            <form onSubmit={handleLogin} autoComplete="off" style={{ display: "grid", gap: 15 }}>
              {loginMode === "email" ? (
                <>
                  <div className="field-group">
                    <label className="field-label">Email Admin</label>
                    <div className="input-wrap">
                      <span className="input-icon">
                        <IconMail />
                      </span>
                      <input
                        type="email"
                        name="admin_email"
                        autoComplete="off"
                        required
                        placeholder="admin@domain.com"
                        value={email}
                        onChange={(e) => setEmail(e.target.value)}
                        className="input-control with-icon"
                      />
                    </div>
                  </div>

                  <div className="field-group">
                    <label className="field-label">Password Akun Admin</label>
                    <div className="input-wrap">
                      <span className="input-icon">
                        <IconLock />
                      </span>
                      <input
                        type={showPassword ? "text" : "password"}
                        name="admin_password"
                        autoComplete="new-password"
                        required
                        placeholder="Masukkan password Anda"
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        className="input-control with-icon with-trailing"
                      />
                      <button
                        type="button"
                        onClick={() => setShowPassword((v) => !v)}
                        className="input-trailing-btn"
                        aria-label="Toggle password"
                      >
                        {showPassword ? <IconEyeOff /> : <IconEye />}
                      </button>
                    </div>
                  </div>
                </>
              ) : (
                <div className="field-group">
                  <label className="field-label">Admin Secret Key</label>
                  <div className="input-wrap">
                    <span className="input-icon">
                      <IconKey />
                    </span>
                    <input
                      type={showPassword ? "text" : "password"}
                      name="admin_secret"
                      autoComplete="new-password"
                      required
                      placeholder="Masukkan Admin Secret"
                      value={adminSecret}
                      onChange={(e) => setAdminSecret(e.target.value)}
                      className="input-control with-icon with-trailing"
                    />
                    <button
                      type="button"
                      onClick={() => setShowPassword((v) => !v)}
                      className="input-trailing-btn"
                      aria-label="Toggle secret"
                    >
                      {showPassword ? <IconEyeOff /> : <IconEye />}
                    </button>
                  </div>
                </div>
              )}

              {loginError && (
                <div
                  style={{
                    padding: "11px 13px",
                    borderRadius: 12,
                    background: "var(--red-soft)",
                    border: "1px solid #fecaca",
                    color: "#b91c1c",
                    fontSize: 13,
                    fontWeight: 600,
                  }}
                >
                  {loginError}
                </div>
              )}

              <button type="submit" disabled={loading} className="btn-primary" style={{ marginTop: 4 }}>
                {loading ? "Memverifikasi Sesi..." : "Masuk ke Dashboard CMS →"}
              </button>
            </form>

            <div
              style={{
                marginTop: 20,
                paddingTop: 16,
                borderTop: "1px solid #f1f5f9",
                display: "flex",
                justifyContent: "space-between",
                alignItems: "center",
                fontSize: 12,
                color: "var(--text-muted)",
              }}
            >
              <span>Sesi cookie terenkripsi HttpOnly</span>
              <a href="/" style={{ color: "var(--brand)", fontWeight: 700, textDecoration: "none" }}>
                ← Status API
              </a>
            </div>
          </div>
        </section>
      </div>
    );
  }

  // ==================== DASHBOARD SHELL ====================
  const maxChartVal = Math.max(
    1,
    ...dailyTrend.map((d) => (chartMetric === "tokens" ? d.totalTokens : d.requests))
  );
  const totalBreakdownTokens = Math.max(
    1,
    endpointBreakdown.reduce((acc, r) => acc + r.totalTokens, 0)
  );

  const navItems: Array<{ key: TabKey; label: string; icon: React.ReactNode; badge?: number; badgeWarn?: boolean }> = [
    { key: "overview", label: "Overview & Token AI", icon: <IconChart /> },
    { key: "users", label: "Manajemen User", icon: <IconUsers />, badge: kpis?.totalUsers },
    {
      key: "subscriptions",
      label: "Langganan Pro",
      icon: <IconCrown />,
      badge: kpis?.pendingUpgrades,
      badgeWarn: (kpis?.pendingUpgrades ?? 0) > 0,
    },
    { key: "bills", label: "Web Shared Bills", icon: <IconLink />, badge: kpis?.sharedBills },
  ];

  const tabMeta: Record<TabKey, { title: string; subtitle: string }> = {
    overview: {
      title: "Overview & Analitik Token AI",
      subtitle: "Pemakaian token OpenRouter/Gemini real-time, tren 14 hari, dan log panggilan AI.",
    },
    users: {
      title: "Manajemen Pengguna",
      subtitle: "Pantau kuota harian, total token, ubah paket Free/Pro, atau suspend akun.",
    },
    subscriptions: {
      title: "Langganan & Upgrade BagiRata Pro",
      subtitle: "Verifikasi permintaan upgrade tertunda, trial aktif, dan riwayat redeem voucher.",
    },
    bills: {
      title: "Link Web Tagihan Interaktif",
      subtitle: "Daftar link tagihan patungan publik yang dibuat oleh pengguna BagiRata.",
    },
  };

  return (
    <div className="cms-layout">
      {/* Left Sidebar (Desktop) */}
      <aside className="cms-sidebar">
        <div style={{ display: "grid", gap: 22 }}>
          <div style={{ padding: "4px 6px", display: "flex", alignItems: "center", gap: 10 }}>
            <img src="/bagirata-logo.png" alt="BagiRata" style={{ height: 34, objectFit: "contain" }} />
          </div>

          <nav style={{ display: "grid", gap: 4 }}>
            <div style={{ fontSize: 11, fontWeight: 700, color: "#94a3b8", padding: "0 12px 6px", letterSpacing: "0.06em" }}>
              MENU UTAMA
            </div>
            {navItems.map((item) => (
              <button
                key={item.key}
                onClick={() => setActiveTab(item.key)}
                className={`cms-nav-btn ${activeTab === item.key ? "active" : ""}`}
              >
                <span style={{ display: "flex", alignItems: "center", gap: 10 }}>
                  <span style={{ opacity: activeTab === item.key ? 1 : 0.72, display: "flex" }}>{item.icon}</span>
                  <span>{item.label}</span>
                </span>
                {item.badge !== undefined && item.badge > 0 && (
                  <span
                    className="badge tabular"
                    style={{
                      background: item.badgeWarn ? "#ffedd5" : activeTab === item.key ? "#bae6fd" : "#f1f5f9",
                      color: item.badgeWarn ? "#c2410c" : activeTab === item.key ? "#0369a1" : "#64748b",
                    }}
                  >
                    {item.badge}
                  </span>
                )}
              </button>
            ))}
          </nav>
        </div>

        {/* Sidebar Footer */}
        <div style={{ display: "grid", gap: 10, paddingTop: 14, borderTop: "1px solid var(--border)" }}>
          <div
            style={{
              padding: "10px 12px",
              borderRadius: 12,
              background: "#f8fafc",
              border: "1px solid #e2e8f0",
            }}
          >
            <div style={{ display: "flex", alignItems: "center", gap: 6, fontSize: 11, fontWeight: 700, color: "#15803d" }}>
              <span style={{ width: 7, height: 7, borderRadius: 99, background: "#16a34a" }} />
              Server Live • sin1
            </div>
            <div
              style={{
                fontSize: 12,
                color: "var(--text-secondary)",
                fontWeight: 600,
                marginTop: 4,
                overflow: "hidden",
                textOverflow: "ellipsis",
                whiteSpace: "nowrap",
              }}
              title={adminLabel}
            >
              {adminLabel || "Administrator"}
            </div>
          </div>

          <button
            onClick={handleLogout}
            className="btn-ghost"
            style={{ width: "100%", color: "var(--red)", borderColor: "#fecaca", background: "#fff5f5" }}
          >
            <IconLogout />
            <span>Keluar CMS</span>
          </button>
        </div>
      </aside>

      {/* Main Content */}
      <div className="cms-main">
        {/* Top Bar */}
        <header className="cms-topbar">
          <div>
            <h1 style={{ margin: 0, fontSize: 20, fontWeight: 800, letterSpacing: "-0.02em" }}>
              {tabMeta[activeTab].title}
            </h1>
            <p style={{ margin: "2px 0 0", fontSize: 12.5, color: "var(--text-muted)" }}>
              {tabMeta[activeTab].subtitle}
            </p>
          </div>

          <div style={{ display: "flex", alignItems: "center", gap: 8, flexWrap: "wrap" }}>
            {todayLabel && (
              <span className="badge" style={{ background: "#eef5fc", color: "#0369a1", padding: "6px 11px", fontSize: 12 }}>
                WIB • {todayLabel}
              </span>
            )}
            <button onClick={loadAllData} className="btn-ghost" disabled={loading}>
              <IconRefresh />
              <span>{loading ? "Memuat..." : "Refresh"}</span>
            </button>
            <a href="/" target="_blank" rel="noreferrer" className="btn-ghost" style={{ textDecoration: "none" }}>
              Status API ↗
            </a>
          </div>
        </header>

        {/* Mobile Tab Strip */}
        <div className="mobile-nav-bar">
          {navItems.map((item) => (
            <button
              key={item.key}
              onClick={() => setActiveTab(item.key)}
              className="action-btn"
              style={{
                background: activeTab === item.key ? "var(--brand)" : "#f1f5f9",
                color: activeTab === item.key ? "#ffffff" : "#475569",
                padding: "8px 13px",
              }}
            >
              {item.label}
            </button>
          ))}
        </div>

        <main className="cms-content">
          {/* ==================== TAB 1: OVERVIEW ==================== */}
          {activeTab === "overview" && (
            <>
              <div className="kpi-grid">
                <KpiTile
                  title="Total Pengguna"
                  value={fmtNum(kpis?.totalUsers ?? 0)}
                  sub={`${kpis?.proUsers ?? 0} Pro • ${kpis?.suspendedUsers ?? 0} Suspended`}
                  icon={<IconUsers />}
                  iconBg="#e0f2fe"
                  iconColor="#0284c7"
                />
                <KpiTile
                  title="Pending Upgrade"
                  value={fmtNum(kpis?.pendingUpgrades ?? 0)}
                  sub="Menunggu approval admin"
                  icon={<IconCrown />}
                  iconBg="#fff4ec"
                  iconColor="#f97316"
                  highlight={(kpis?.pendingUpgrades ?? 0) > 0}
                  onClick={() => setActiveTab("subscriptions")}
                />
                <KpiTile
                  title="Request AI Hari Ini"
                  value={fmtNum(kpis?.todayRequests ?? 0)}
                  sub={`Total: ${fmtNum(kpis?.allTimeRequests ?? 0)} panggilan`}
                  icon={<IconSparkles />}
                  iconBg="#dcfce7"
                  iconColor="#16a34a"
                />
                <KpiTile
                  title="Token AI Hari Ini"
                  value={fmtCompact(kpis?.todayTotalTokens ?? 0)}
                  sub={`In ${fmtCompact(kpis?.todayPromptTokens ?? 0)} • Out ${fmtCompact(kpis?.todayCompletionTokens ?? 0)}`}
                  icon={<IconChart />}
                  iconBg="#ede9fe"
                  iconColor="#7c3aed"
                />
                <KpiTile
                  title="Total Token All-Time"
                  value={fmtCompact(kpis?.allTimeTotalTokens ?? 0)}
                  sub={`${fmtNum(kpis?.allTimeTotalTokens ?? 0)} token`}
                  icon={<IconDatabase />}
                  iconBg="#f1f5f9"
                  iconColor="#0f172a"
                />
                <KpiTile
                  title="Web Shared Bills"
                  value={fmtNum(kpis?.sharedBills ?? 0)}
                  sub="Link tagihan aktif"
                  icon={<IconLink />}
                  iconBg="#ccfbf1"
                  iconColor="#0d9488"
                  onClick={() => setActiveTab("bills")}
                />
              </div>

              {/* 14-Day Interactive Token & Request Chart */}
              <div className="cms-card">
                <div
                  style={{
                    display: "flex",
                    justifyContent: "space-between",
                    alignItems: "center",
                    flexWrap: "wrap",
                    gap: 12,
                    marginBottom: 18,
                  }}
                >
                  <div>
                    <h2 style={{ margin: 0, fontSize: 16, fontWeight: 800 }}>Tren Pemakaian AI (14 Hari Terakhir)</h2>
                    <p style={{ margin: "3px 0 0", fontSize: 12.5, color: "var(--text-muted)" }}>
                      {hoveredDay
                        ? `${hoveredDay.usageDate} • ${fmtNum(hoveredDay.totalTokens)} token (In ${fmtNum(hoveredDay.promptTokens)} / Out ${fmtNum(hoveredDay.completionTokens)}) • ${fmtNum(hoveredDay.requests)} req`
                        : "Arahkan kursor ke batang grafik untuk detail input/output token per tanggal."}
                    </p>
                  </div>

                  <div style={{ display: "flex", alignItems: "center", gap: 12, flexWrap: "wrap" }}>
                    {chartMetric === "tokens" && (
                      <div style={{ display: "flex", gap: 10, fontSize: 11.5, color: "var(--text-muted)", fontWeight: 600 }}>
                        <span style={{ display: "inline-flex", alignItems: "center", gap: 5 }}>
                          <span style={{ width: 9, height: 9, borderRadius: 3, background: "#0284c7" }} /> Input Token
                        </span>
                        <span style={{ display: "inline-flex", alignItems: "center", gap: 5 }}>
                          <span style={{ width: 9, height: 9, borderRadius: 3, background: "#f97316" }} /> Output Token
                        </span>
                      </div>
                    )}
                    <div className="seg-track" style={{ width: 196 }}>
                      <button
                        type="button"
                        onClick={() => setChartMetric("tokens")}
                        className={`seg-btn ${chartMetric === "tokens" ? "active" : ""}`}
                        style={{ padding: "6px 8px", fontSize: 12 }}
                      >
                        Total Token
                      </button>
                      <button
                        type="button"
                        onClick={() => setChartMetric("requests")}
                        className={`seg-btn ${chartMetric === "requests" ? "active" : ""}`}
                        style={{ padding: "6px 8px", fontSize: 12 }}
                      >
                        Request
                      </button>
                    </div>
                  </div>
                </div>

                {dailyTrend.length === 0 ? (
                  <EmptyState
                    title="Belum ada pemakaian AI tercatat"
                    desc="Grafik token akan otomatis terisi begitu pengguna melakukan Scan Struk, Rekam Audio, Auto-Mapping, atau Catatan WA."
                  />
                ) : (
                  <div
                    style={{
                      display: "flex",
                      alignItems: "flex-end",
                      gap: 10,
                      height: 205,
                      padding: "16px 8px 6px",
                      borderRadius: 16,
                      background: "linear-gradient(180deg, #f8fbff 0%, #ffffff 100%)",
                      border: "1px solid #eef2f7",
                      overflowX: "auto",
                    }}
                  >
                    {dailyTrend.map((d) => {
                      const val = chartMetric === "tokens" ? d.totalTokens : d.requests;
                      const heightPx = Math.max(10, Math.round((val / maxChartVal) * 145));
                      const outRatio = d.totalTokens > 0 ? d.completionTokens / d.totalTokens : 0;
                      const outPx = chartMetric === "tokens" ? Math.max(d.completionTokens > 0 ? 4 : 0, Math.round(heightPx * outRatio)) : 0;
                      const inPx = Math.max(4, heightPx - outPx);

                      return (
                        <div
                          key={d.usageDate}
                          className="chart-bar-col"
                          onMouseEnter={() => setHoveredDay(d)}
                          onMouseLeave={() => setHoveredDay(null)}
                        >
                          <span className="tabular" style={{ fontSize: 10.5, fontWeight: 700, color: "#475569" }}>
                            {fmtCompact(val)}
                          </span>
                          <div className="chart-bar-stack" style={{ height: heightPx }}>
                            {chartMetric === "tokens" && outPx > 0 && (
                              <div style={{ height: outPx, background: "linear-gradient(180deg, #fb923c 0%, #f97316 100%)" }} />
                            )}
                            <div
                              style={{
                                height: inPx,
                                background:
                                  chartMetric === "tokens"
                                    ? "linear-gradient(180deg, #38bdf8 0%, #0284c7 100%)"
                                    : "linear-gradient(180deg, #34d399 0%, #16a34a 100%)",
                              }}
                            />
                          </div>
                          <span className="tabular" style={{ fontSize: 10.5, color: "#64748b", fontWeight: 600 }}>
                            {d.usageDate.slice(5)}
                          </span>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>

              {/* 2-Col Analytics: Breakdown by Endpoint + Top Token Users */}
              <div className="two-col-grid">
                <div className="cms-card">
                  <h2 style={{ margin: "0 0 14px", fontSize: 15.5, fontWeight: 800 }}>Distribusi Token per Fitur &amp; Model</h2>
                  {endpointBreakdown.length === 0 ? (
                    <EmptyState title="Belum ada breakdown fitur" desc="Log fitur akan muncul otomatis setelah pemakaian AI pertama." />
                  ) : (
                    <div style={{ display: "grid", gap: 14 }}>
                      {endpointBreakdown.map((row, idx) => {
                        const sharePct = Math.round((row.totalTokens / totalBreakdownTokens) * 100);
                        const bc = endpointBadgeColors(row.endpoint);
                        return (
                          <div key={`${row.endpoint}-${row.model}-${idx}`} style={{ display: "grid", gap: 6 }}>
                            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8 }}>
                              <div style={{ display: "flex", alignItems: "center", gap: 8, flexWrap: "wrap" }}>
                                <span className="badge" style={{ background: bc.bg, color: bc.color }}>
                                  {row.endpoint}
                                </span>
                                <code style={{ fontSize: 11, color: "var(--text-muted)" }}>{row.model}</code>
                              </div>
                              <div className="tabular" style={{ fontSize: 12.5, fontWeight: 800 }}>
                                {fmtNum(row.totalTokens)} tok <span style={{ color: "var(--text-muted)", fontWeight: 600 }}>({row.calls}x)</span>
                              </div>
                            </div>
                            <div style={{ height: 7, borderRadius: 99, background: "#f1f5f9", overflow: "hidden" }}>
                              <div
                                style={{
                                  height: "100%",
                                  width: `${Math.max(4, sharePct)}%`,
                                  background: bc.color,
                                  borderRadius: 99,
                                }}
                              />
                            </div>
                            <div className="tabular" style={{ fontSize: 11, color: "var(--text-muted)", display: "flex", justifyContent: "space-between" }}>
                              <span>Input: {fmtNum(row.promptTokens)} • Output: {fmtNum(row.completionTokens)}</span>
                              <span>{sharePct}%</span>
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>

                <div className="cms-card">
                  <h2 style={{ margin: "0 0 14px", fontSize: 15.5, fontWeight: 800 }}>Top Pemakai Token AI</h2>
                  {topTokenUsers.length === 0 ? (
                    <EmptyState title="Belum ada user" desc="User terdaftar akan muncul di papan peringkat ini." />
                  ) : (
                    <div style={{ display: "grid", gap: 10 }}>
                      {topTokenUsers.map((u, idx) => (
                        <div
                          key={u.id}
                          style={{
                            display: "flex",
                            alignItems: "center",
                            justifyContent: "space-between",
                            gap: 10,
                            padding: "10px 12px",
                            borderRadius: 14,
                            background: "#f8fafc",
                            border: "1px solid #eef2f7",
                          }}
                        >
                          <div style={{ display: "flex", alignItems: "center", gap: 10, minWidth: 0 }}>
                            <span style={{ fontSize: 12, fontWeight: 800, color: "#94a3b8", width: 18 }}>#{idx + 1}</span>
                            <div
                              style={{
                                width: 32,
                                height: 32,
                                borderRadius: 10,
                                background: avatarColor(u.email),
                                color: "#ffffff",
                                display: "flex",
                                alignItems: "center",
                                justifyContent: "center",
                                fontWeight: 800,
                                fontSize: 13,
                                flexShrink: 0,
                              }}
                            >
                              {(u.name || u.email).charAt(0).toUpperCase()}
                            </div>
                            <div style={{ minWidth: 0 }}>
                              <div style={{ fontSize: 13, fontWeight: 700, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                                {u.name}
                              </div>
                              <div style={{ fontSize: 11.5, color: "var(--text-muted)", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                                {u.email}
                              </div>
                            </div>
                          </div>
                          <div style={{ textAlign: "right", flexShrink: 0 }}>
                            <div className="tabular" style={{ fontSize: 13, fontWeight: 800, color: "var(--brand-dark)" }}>
                              {fmtCompact(u.totalTokens)} tok
                            </div>
                            <div className="tabular" style={{ fontSize: 11, color: "var(--text-muted)" }}>
                              {u.totalRequests} req
                            </div>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>

              {/* Recent AI Token Usage Logs */}
              <div className="cms-card">
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 14 }}>
                  <h2 style={{ margin: 0, fontSize: 15.5, fontWeight: 800 }}>Log Pemakaian Token AI Terbaru</h2>
                  <span className="badge" style={{ background: "#f1f5f9", color: "#475569" }}>
                    {recentLogs.length} panggilan terakhir
                  </span>
                </div>
                <div className="cms-table-wrap">
                  <table className="cms-table">
                    <thead>
                      <tr>
                        <th>Waktu (UTC)</th>
                        <th>Pengguna</th>
                        <th>Fitur</th>
                        <th>Model</th>
                        <th>Input / Output</th>
                        <th>Total Token</th>
                      </tr>
                    </thead>
                    <tbody>
                      {recentLogs.length === 0 ? (
                        <tr>
                          <td colSpan={6} style={{ textAlign: "center", color: "var(--text-muted)", padding: 28 }}>
                            Belum ada log pemakaian token AI.
                          </td>
                        </tr>
                      ) : (
                        recentLogs.map((log) => {
                          const bc = endpointBadgeColors(log.endpoint);
                          return (
                            <tr key={log.id}>
                              <td className="tabular" style={{ fontSize: 12, color: "var(--text-muted)", whiteSpace: "nowrap" }}>
                                {log.createdAt.slice(0, 19).replace("T", " ")}
                              </td>
                              <td>
                                <div style={{ fontWeight: 700, fontSize: 13 }}>{log.userName}</div>
                                <div style={{ fontSize: 11.5, color: "var(--text-muted)" }}>{log.userEmail}</div>
                              </td>
                              <td>
                                <span className="badge" style={{ background: bc.bg, color: bc.color }}>
                                  {log.endpoint}
                                </span>
                              </td>
                              <td>
                                <code style={{ fontSize: 11.5, background: "#f1f5f9", padding: "3px 7px", borderRadius: 6 }}>
                                  {log.model}
                                </code>
                              </td>
                              <td className="tabular" style={{ fontSize: 12, color: "var(--text-secondary)" }}>
                                {fmtNum(log.promptTokens)} / {fmtNum(log.completionTokens)}
                              </td>
                              <td className="tabular">
                                <strong style={{ color: "var(--brand-dark)" }}>{fmtNum(log.totalTokens)}</strong>
                              </td>
                            </tr>
                          );
                        })
                      )}
                    </tbody>
                  </table>
                </div>
              </div>
            </>
          )}

          {/* ==================== TAB 2: USERS ==================== */}
          {activeTab === "users" && (
            <div className="cms-card">
              <div style={{ display: "flex", gap: 10, flexWrap: "wrap", alignItems: "center", marginBottom: 18 }}>
                <div className="input-wrap" style={{ flex: "1 1 260px" }}>
                  <span className="input-icon">
                    <IconSearch />
                  </span>
                  <input
                    placeholder="Cari nama atau email pengguna..."
                    value={userSearch}
                    onChange={(e) => setUserSearch(e.target.value)}
                    className="input-control with-icon"
                    style={{ height: 42 }}
                  />
                </div>
                <div className="seg-track" style={{ width: 240, gridTemplateColumns: "1fr 1fr 1fr" }}>
                  {(["all", "pro", "free"] as const).map((p) => (
                    <button
                      key={p}
                      type="button"
                      onClick={() => setUserPlanFilter(p)}
                      className={`seg-btn ${userPlanFilter === p ? "active" : ""}`}
                      style={{ padding: "7px 8px", fontSize: 12 }}
                    >
                      {p === "all" ? "Semua" : p.toUpperCase()}
                    </button>
                  ))}
                </div>
              </div>

              <div className="cms-table-wrap">
                <table className="cms-table">
                  <thead>
                    <tr>
                      <th>Pengguna</th>
                      <th>Paket &amp; Masa Aktif</th>
                      <th>Kuota Hari Ini</th>
                      <th>Total Token</th>
                      <th>Status</th>
                      <th>Kelola</th>
                    </tr>
                  </thead>
                  <tbody>
                    {users.length === 0 ? (
                      <tr>
                        <td colSpan={6} style={{ textAlign: "center", color: "var(--text-muted)", padding: 32 }}>
                          Tidak ada user yang cocok dengan filter.
                        </td>
                      </tr>
                    ) : (
                      users.map((u) => {
                        const pct = Math.min(100, Math.round((u.todayRequests / Math.max(1, u.dailyAiLimit)) * 100));
                        return (
                          <tr key={u.id}>
                            <td>
                              <div style={{ display: "flex", alignItems: "center", gap: 11 }}>
                                <div
                                  style={{
                                    width: 36,
                                    height: 36,
                                    borderRadius: 11,
                                    background: avatarColor(u.email),
                                    color: "#ffffff",
                                    display: "flex",
                                    alignItems: "center",
                                    justifyContent: "center",
                                    fontWeight: 800,
                                    fontSize: 14,
                                    flexShrink: 0,
                                  }}
                                >
                                  {(u.name || u.email).charAt(0).toUpperCase()}
                                </div>
                                <div>
                                  <div style={{ display: "flex", alignItems: "center", gap: 6 }}>
                                    <strong>{u.name}</strong>
                                    {u.role === "admin" && (
                                      <span className="badge" style={{ background: "#ede9fe", color: "#6d28d9" }}>
                                        ADMIN
                                      </span>
                                    )}
                                  </div>
                                  <div style={{ fontSize: 12, color: "var(--text-muted)" }}>
                                    {u.email} {u.hasGoogle ? "• Google" : "• Email"}
                                  </div>
                                </div>
                              </div>
                            </td>
                            <td>
                              <span
                                className="badge"
                                style={{
                                  background: u.plan === "pro" ? "#fff4ec" : "#e0f2fe",
                                  color: u.plan === "pro" ? "#ea580c" : "#0369a1",
                                }}
                              >
                                {u.plan === "pro" ? "★ PRO" : "FREE"}
                              </span>
                              {u.planExpiresAt && (
                                <div style={{ fontSize: 11, color: "var(--text-muted)", marginTop: 4 }}>
                                  s.d. {u.planExpiresAt.slice(0, 10)}
                                </div>
                              )}
                            </td>
                            <td style={{ minWidth: 150 }}>
                              <div className="tabular" style={{ fontSize: 12, fontWeight: 700, display: "flex", justifyContent: "space-between", marginBottom: 4 }}>
                                <span>{u.todayRequests} / {u.dailyAiLimit} req</span>
                                <span style={{ color: "var(--text-muted)" }}>{pct}%</span>
                              </div>
                              <div style={{ height: 6, borderRadius: 99, background: "#eef2f7", overflow: "hidden" }}>
                                <div
                                  style={{
                                    height: "100%",
                                    width: `${pct}%`,
                                    background: pct >= 95 ? "#dc2626" : pct >= 70 ? "#f97316" : "#0284c7",
                                    borderRadius: 99,
                                  }}
                                />
                              </div>
                              <div className="tabular" style={{ fontSize: 11, color: "var(--text-muted)", marginTop: 3 }}>
                                {fmtCompact(u.todayTokens)} token hari ini
                              </div>
                            </td>
                            <td className="tabular">
                              <strong>{fmtNum(u.totalTokens)}</strong>
                              <div style={{ fontSize: 11, color: "var(--text-muted)" }}>{fmtNum(u.totalRequests)} panggilan</div>
                            </td>
                            <td>
                              <span
                                className="badge"
                                style={{
                                  background: u.isActive ? "#dcfce7" : "#fee2e2",
                                  color: u.isActive ? "#15803d" : "#b91c1c",
                                }}
                              >
                                {u.isActive ? "● Aktif" : "● Suspended"}
                              </span>
                            </td>
                            <td>
                              <div style={{ display: "flex", gap: 6, flexWrap: "wrap" }}>
                                <button
                                  onClick={() => openEditUserModal(u)}
                                  className="action-btn"
                                  style={{ background: "#e0f2fe", color: "#0369a1" }}
                                >
                                  Edit Plan/Limit
                                </button>
                                <button
                                  onClick={() =>
                                    updateUser(
                                      u.id,
                                      { isActive: !u.isActive },
                                      u.isActive ? `Akun ${u.email} disuspend.` : `Akun ${u.email} diaktifkan.`
                                    )
                                  }
                                  className="action-btn"
                                  style={{
                                    background: u.isActive ? "#fef3c7" : "#dcfce7",
                                    color: u.isActive ? "#b45309" : "#15803d",
                                  }}
                                >
                                  {u.isActive ? "Suspend" : "Aktifkan"}
                                </button>
                                <button
                                  onClick={() => setDeletingUser(u)}
                                  className="action-btn"
                                  style={{ background: "#fee2e2", color: "#b91c1c" }}
                                >
                                  Hapus
                                </button>
                              </div>
                            </td>
                          </tr>
                        );
                      })
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* ==================== TAB 3: SUBSCRIPTIONS ==================== */}
          {activeTab === "subscriptions" && (
            <>
              {pendingSubscriptions.length > 0 && (
                <div className="cms-card" style={{ borderColor: "#fed7aa", background: "linear-gradient(180deg, #fffaf5 0%, #ffffff 100%)" }}>
                  <div style={{ display: "flex", alignItems: "center", gap: 8, marginBottom: 14 }}>
                    <span className="badge" style={{ background: "#ffedd5", color: "#c2410c" }}>
                      {pendingSubscriptions.length} MENUNGGU APPROVAL
                    </span>
                    <h2 style={{ margin: 0, fontSize: 15.5, fontWeight: 800 }}>Antrean Upgrade BagiRata Pro</h2>
                  </div>

                  <div style={{ display: "grid", gap: 10 }}>
                    {pendingSubscriptions.map((s) => (
                      <div
                        key={s.id}
                        style={{
                          display: "flex",
                          flexWrap: "wrap",
                          alignItems: "center",
                          justifyContent: "space-between",
                          gap: 12,
                          padding: "14px 16px",
                          borderRadius: 14,
                          background: "#ffffff",
                          border: "1px solid #fed7aa",
                        }}
                      >
                        <div>
                          <div style={{ fontWeight: 800, fontSize: 14.5 }}>
                            {s.userName} <span style={{ fontWeight: 500, color: "var(--text-muted)" }}>({s.userEmail})</span>
                          </div>
                          <div style={{ fontSize: 12.5, color: "var(--text-secondary)", marginTop: 3 }}>
                            Paket <strong>{s.planCode}</strong> • <strong>{fmtRp(s.amountIdr)}</strong> • Kode Ref:{" "}
                            <code style={{ background: "#fff4ec", color: "#c2410c", padding: "2px 6px", borderRadius: 6, fontWeight: 700 }}>
                              {s.referenceCode}
                            </code>
                          </div>
                        </div>
                        <div style={{ display: "flex", gap: 8 }}>
                          <button
                            onClick={() => handleSubscriptionAction(s.id, "approve")}
                            className="action-btn"
                            style={{ background: "#16a34a", color: "#ffffff", padding: "9px 14px", fontSize: 12.5 }}
                          >
                            ✓ Approve &amp; Aktifkan Pro
                          </button>
                          <button
                            onClick={() => handleSubscriptionAction(s.id, "reject")}
                            className="action-btn"
                            style={{ background: "#fee2e2", color: "#b91c1c", padding: "9px 14px", fontSize: 12.5 }}
                          >
                            Tolak
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              <div className="cms-card">
                <h2 style={{ margin: "0 0 14px", fontSize: 15.5, fontWeight: 800 }}>Seluruh Riwayat Langganan &amp; Voucher</h2>
                <div className="cms-table-wrap">
                  <table className="cms-table">
                    <thead>
                      <tr>
                        <th>Pengguna</th>
                        <th>Paket &amp; Metode</th>
                        <th>Ref / Voucher</th>
                        <th>Nominal</th>
                        <th>Status</th>
                        <th>Berakhir</th>
                        <th>Aksi</th>
                      </tr>
                    </thead>
                    <tbody>
                      {subscriptions.length === 0 ? (
                        <tr>
                          <td colSpan={7} style={{ textAlign: "center", color: "var(--text-muted)", padding: 32 }}>
                            Belum ada transaksi langganan, trial, atau redeem voucher.
                          </td>
                        </tr>
                      ) : (
                        subscriptions.map((s) => (
                          <tr key={s.id}>
                            <td>
                              <strong>{s.userName}</strong>
                              <div style={{ fontSize: 12, color: "var(--text-muted)" }}>{s.userEmail}</div>
                            </td>
                            <td>
                              <strong>{s.planCode}</strong>
                              <div style={{ fontSize: 11.5, color: "var(--text-muted)" }}>{s.paymentMethod}</div>
                            </td>
                            <td>
                              <code style={{ fontSize: 12 }}>{s.referenceCode || "-"}</code>
                              {s.voucherCode && (
                                <div style={{ fontSize: 11, color: "var(--brand)", fontWeight: 700 }}>
                                  Voucher: {s.voucherCode}
                                </div>
                              )}
                            </td>
                            <td className="tabular" style={{ fontWeight: 700 }}>
                              {s.amountIdr > 0 ? fmtRp(s.amountIdr) : "Gratis"}
                            </td>
                            <td>
                              <span
                                className="badge"
                                style={{
                                  background:
                                    s.status === "active"
                                      ? "#dcfce7"
                                      : s.status === "pending"
                                        ? "#fef3c7"
                                        : "#f1f5f9",
                                  color:
                                    s.status === "active"
                                      ? "#15803d"
                                      : s.status === "pending"
                                        ? "#b45309"
                                        : "#64748b",
                                }}
                              >
                                {s.status.toUpperCase()}
                              </span>
                            </td>
                            <td className="tabular" style={{ fontSize: 12.5, color: "var(--text-secondary)" }}>
                              {s.expiresAt ? s.expiresAt.slice(0, 10) : "-"}
                            </td>
                            <td>
                              {s.status === "pending" && (
                                <div style={{ display: "flex", gap: 6 }}>
                                  <button
                                    onClick={() => handleSubscriptionAction(s.id, "approve")}
                                    className="action-btn"
                                    style={{ background: "#16a34a", color: "#ffffff" }}
                                  >
                                    Approve
                                  </button>
                                  <button
                                    onClick={() => handleSubscriptionAction(s.id, "reject")}
                                    className="action-btn"
                                    style={{ background: "#fee2e2", color: "#b91c1c" }}
                                  >
                                    Tolak
                                  </button>
                                </div>
                              )}
                              {s.status === "active" && (
                                <button
                                  onClick={() => handleSubscriptionAction(s.id, "cancel")}
                                  className="action-btn"
                                  style={{ background: "#fee2e2", color: "#b91c1c" }}
                                >
                                  Batalkan
                                </button>
                              )}
                            </td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </div>
              </div>
            </>
          )}

          {/* ==================== TAB 4: SHARED BILLS ==================== */}
          {activeTab === "bills" && (
            <div className="cms-card">
              <h2 style={{ margin: "0 0 14px", fontSize: 15.5, fontWeight: 800 }}>Link Web Tagihan Interaktif</h2>
              {sharedBills.length === 0 ? (
                <EmptyState
                  title="Belum ada link tagihan dibuat"
                  desc="Begitu pengguna menekan 'Buat Link Web Tagihan' di layar Kirim WA, daftar link akan tampil di sini."
                />
              ) : (
                <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fill, minmax(280px, 1fr))", gap: 12 }}>
                  {sharedBills.map((b) => (
                    <div
                      key={b.code}
                      style={{
                        padding: 16,
                        borderRadius: 16,
                        border: "1px solid var(--border)",
                        background: "#f8fafc",
                        display: "grid",
                        gap: 10,
                      }}
                    >
                      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
                        <code style={{ fontSize: 12, fontWeight: 700, color: "var(--brand-dark)", background: "#e0f2fe", padding: "3px 8px", borderRadius: 8 }}>
                          {b.code}
                        </code>
                        <span style={{ fontSize: 11, color: "var(--text-muted)" }}>{b.updatedAt.slice(0, 10)}</span>
                      </div>
                      <div>
                        <div style={{ fontWeight: 800, fontSize: 15 }}>{b.billTitle}</div>
                        <div style={{ fontSize: 12, color: "var(--text-muted)", marginTop: 2 }}>Oleh: {b.ownerEmail}</div>
                      </div>
                      <a
                        href={`/bill/${b.code}`}
                        target="_blank"
                        rel="noreferrer"
                        className="btn-ghost"
                        style={{ textDecoration: "none", width: "100%", height: 36, color: "var(--brand-dark)" }}
                      >
                        Buka Halaman Tagihan ↗
                      </a>
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}
        </main>
      </div>

      {/* ==================== IN-APP MODAL: EDIT USER PLAN & LIMIT ==================== */}
      {editingUser && (
        <div className="modal-backdrop" onClick={() => setEditingUser(null)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ margin: "0 0 4px", fontSize: 18, fontWeight: 800 }}>Kelola Paket &amp; Kuota User</h3>
            <p style={{ margin: "0 0 18px", fontSize: 13, color: "var(--text-muted)" }}>
              {editingUser.name} ({editingUser.email})
            </p>

            <form onSubmit={submitEditUserModal} style={{ display: "grid", gap: 14 }}>
              <div className="field-group">
                <label className="field-label">Paket Aktif</label>
                <div className="seg-track">
                  <button
                    type="button"
                    onClick={() => {
                      setEditPlan("free");
                      setEditLimit("30");
                    }}
                    className={`seg-btn ${editPlan === "free" ? "active" : ""}`}
                  >
                    FREE (30/hari)
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setEditPlan("pro");
                      if (Number(editLimit) < 300) setEditLimit("300");
                      if (editExtendDays === "0") setEditExtendDays("30");
                    }}
                    className={`seg-btn ${editPlan === "pro" ? "active" : ""}`}
                  >
                    ★ PRO (300+/hari)
                  </button>
                </div>
              </div>

              <div className="field-group">
                <label className="field-label">Limit Request AI Harian</label>
                <input
                  type="number"
                  min={1}
                  max={10000}
                  value={editLimit}
                  onChange={(e) => setEditLimit(e.target.value)}
                  className="input-control"
                />
              </div>

              {editPlan === "pro" && (
                <div className="field-group">
                  <label className="field-label">Perpanjang Masa Aktif Pro (Hari)</label>
                  <div style={{ display: "flex", gap: 6, marginBottom: 4 }}>
                    {["0", "7", "30", "365"].map((d) => (
                      <button
                        key={d}
                        type="button"
                        onClick={() => setEditExtendDays(d)}
                        className="action-btn"
                        style={{
                          background: editExtendDays === d ? "var(--brand)" : "#f1f5f9",
                          color: editExtendDays === d ? "#ffffff" : "#475569",
                        }}
                      >
                        {d === "0" ? "Tetap" : `+${d}h`}
                      </button>
                    ))}
                  </div>
                  <input
                    type="number"
                    min={0}
                    max={3650}
                    value={editExtendDays}
                    onChange={(e) => setEditExtendDays(e.target.value)}
                    className="input-control"
                  />
                </div>
              )}

              <div style={{ display: "flex", justifyContent: "flex-end", gap: 8, marginTop: 6 }}>
                <button type="button" onClick={() => setEditingUser(null)} className="btn-ghost">
                  Batal
                </button>
                <button type="submit" className="btn-primary" style={{ height: 40 }}>
                  Simpan Perubahan
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* ==================== IN-APP MODAL: DELETE CONFIRM ==================== */}
      {deletingUser && (
        <div className="modal-backdrop" onClick={() => setDeletingUser(null)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ margin: "0 0 8px", fontSize: 18, fontWeight: 800, color: "var(--red)" }}>
              Hapus User Permanen?
            </h3>
            <p style={{ margin: "0 0 18px", fontSize: 13.5, color: "var(--text-secondary)", lineHeight: 1.55 }}>
              User <strong>{deletingUser.email}</strong> beserta seluruh data Cloud Sync, riwayat langganan, dan log pemakaian AI-nya akan dihapus permanen.
            </p>
            <div style={{ display: "flex", justifyContent: "flex-end", gap: 8 }}>
              <button onClick={() => setDeletingUser(null)} className="btn-ghost">
                Batal
              </button>
              <button
                onClick={confirmDeleteUser}
                className="action-btn"
                style={{ background: "var(--red)", color: "#ffffff", padding: "10px 16px", fontSize: 13 }}
              >
                Ya, Hapus Permanen
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Floating Toast */}
      {toast && (
        <div
          className="toast-float"
          style={{ background: toast.isError ? "#991b1b" : "#0f172a" }}
        >
          <span>{toast.isError ? "⚠" : "✓"}</span>
          <span>{toast.text}</span>
        </div>
      )}
    </div>
  );
}

function KpiTile({
  title,
  value,
  sub,
  icon,
  iconBg,
  iconColor,
  highlight = false,
  onClick,
}: {
  title: string;
  value: string;
  sub: string;
  icon: React.ReactNode;
  iconBg: string;
  iconColor: string;
  highlight?: boolean;
  onClick?: () => void;
}) {
  return (
    <div
      className="kpi-card"
      onClick={onClick}
      style={{
        cursor: onClick ? "pointer" : "default",
        borderColor: highlight ? "#fdba74" : "var(--border)",
        background: highlight ? "linear-gradient(180deg, #fffaf5 0%, #ffffff 100%)" : "#ffffff",
      }}
    >
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
        <span style={{ fontSize: 12, fontWeight: 700, color: "var(--text-muted)" }}>{title}</span>
        <span
          style={{
            width: 34,
            height: 34,
            borderRadius: 10,
            background: iconBg,
            color: iconColor,
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
          }}
        >
          {icon}
        </span>
      </div>
      <div className="tabular" style={{ fontSize: 27, fontWeight: 800, letterSpacing: "-0.03em", color: "var(--text)" }}>
        {value}
      </div>
      <div style={{ fontSize: 11.5, color: "var(--text-muted)", fontWeight: 500 }}>{sub}</div>
    </div>
  );
}

function EmptyState({ title, desc }: { title: string; desc: string }) {
  return (
    <div
      style={{
        padding: "28px 16px",
        textAlign: "center",
        borderRadius: 14,
        background: "#f8fafc",
        border: "1px dashed #cbd5e1",
      }}
    >
      <div style={{ fontWeight: 700, fontSize: 14, color: "var(--text)" }}>{title}</div>
      <div style={{ fontSize: 12.5, color: "var(--text-muted)", marginTop: 4 }}>{desc}</div>
    </div>
  );
}

/* ==================== CRISP INLINE SVG ICONS ==================== */

function IconChart() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round" strokeLinejoin="round">
      <path d="M3 3v18h18" />
      <rect x="7" y="10" width="3" height="7" rx="1" />
      <rect x="12" y="6" width="3" height="11" rx="1" />
      <rect x="17" y="13" width="3" height="4" rx="1" />
    </svg>
  );
}

function IconUsers() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round" strokeLinejoin="round">
      <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
      <circle cx="9" cy="7" r="4" />
      <path d="M22 21v-2a4 4 0 0 0-3-3.87" />
      <path d="M16 3.13a4 4 0 0 1 0 7.75" />
    </svg>
  );
}

function IconCrown() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round" strokeLinejoin="round">
      <path d="m2 7 4.4 5.5L12 5l5.6 7.5L22 7l-2 12H4L2 7Z" />
    </svg>
  );
}

function IconLink() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round" strokeLinejoin="round">
      <path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71" />
      <path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71" />
    </svg>
  );
}

function IconSparkles() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round" strokeLinejoin="round">
      <path d="m12 3 1.9 5.8L20 11l-6.1 2.2L12 19l-1.9-5.8L4 11l6.1-2.2L12 3Z" />
    </svg>
  );
}

function IconDatabase() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round" strokeLinejoin="round">
      <ellipse cx="12" cy="5" rx="9" ry="3" />
      <path d="M3 5v14a9 3 0 0 0 18 0V5" />
      <path d="M3 12a9 3 0 0 0 18 0" />
    </svg>
  );
}

function IconMail() {
  return (
    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <rect width="20" height="16" x="2" y="4" rx="2" />
      <path d="m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7" />
    </svg>
  );
}

function IconLock() {
  return (
    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <rect width="18" height="11" x="3" y="11" rx="2" />
      <path d="M7 11V7a5 5 0 0 1 10 0v4" />
    </svg>
  );
}

function IconKey() {
  return (
    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="7.5" cy="15.5" r="5.5" />
      <path d="m21 2-9.6 9.6" />
      <path d="m15.5 7.5 3 3L22 7l-3-3" />
    </svg>
  );
}

function IconEye() {
  return (
    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <path d="M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z" />
      <circle cx="12" cy="12" r="3" />
    </svg>
  );
}

function IconEyeOff() {
  return (
    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <path d="M9.88 9.88a3 3 0 1 0 4.24 4.24" />
      <path d="M10.73 5.08A10.43 10.43 0 0 1 12 5c7 0 10 7 10 7a13.16 13.16 0 0 1-1.67 2.68" />
      <path d="M6.61 6.61A13.53 13.53 0 0 0 2 12s3 7 10 7a9.74 9.74 0 0 0 5.39-1.61" />
      <line x1="2" x2="22" y1="2" y2="22" />
    </svg>
  );
}

function IconSearch() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="11" cy="11" r="8" />
      <path d="m21 21-4.3-4.3" />
    </svg>
  );
}

function IconRefresh() {
  return (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
      <path d="M21 12a9 9 0 1 1-2.64-6.36" />
      <polyline points="21 3 21 9 15 9" />
    </svg>
  );
}

function IconLogout() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round" strokeLinejoin="round">
      <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
      <polyline points="16 17 21 12 16 7" />
      <line x1="21" x2="9" y1="12" y2="12" />
    </svg>
  );
}
