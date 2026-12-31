import crypto from "node:crypto";
import { ensureSchema, getSql } from "./db";
import { getDefaultDailyAiLimit, type UserRecord } from "./auth";

export interface SubscriptionPlanCatalogItem {
  code: string;
  name: string;
  priceIdr: number;
  durationDays: number;
  dailyAiLimit: number;
  badge: string;
  features: string[];
}

export const SUBSCRIPTION_PLANS: SubscriptionPlanCatalogItem[] = [
  {
    code: "pro_monthly",
    name: "BagiRata Pro Bulanan",
    priceIdr: 29000,
    durationDays: 30,
    dailyAiLimit: 300,
    badge: "Populer",
    features: [
      "300 request AI / hari (10x lipat dari Free)",
      "Scan Struk AI, Rekam Audio & Auto-Mapping prioritas",
      "Cloud Sync lintas perangkat tanpa batas",
      "Bebas isi API Key & bebas iklan",
    ],
  },
  {
    code: "pro_yearly",
    name: "BagiRata Pro Tahunan",
    priceIdr: 249000,
    durationDays: 365,
    dailyAiLimit: 500,
    badge: "Hemat 28%",
    features: [
      "500 request AI / hari untuk grup & trip rutin",
      "Semua fitur Pro Bulanan + kuota ekstra",
      "Hemat Rp 99.000 dibanding bayar bulanan",
      "Cloud Sync & backup riwayat permanen",
    ],
  },
];

export const TRIAL_DURATION_DAYS = 7;
export const TRIAL_DAILY_AI_LIMIT = 300;
export const VOUCHER_DURATION_DAYS = 30;
export const VOUCHER_DAILY_AI_LIMIT = 300;

export function getAllowedVoucherCodes(): Set<string> {
  const raw = process.env.PRO_VOUCHER_CODES?.trim() || "BAGIRATAPRO,LAUNCHPRO";
  return new Set(
    raw
      .split(",")
      .map((c) => c.trim().toUpperCase())
      .filter(Boolean)
  );
}

export function findPlanByCode(code: string): SubscriptionPlanCatalogItem | undefined {
  return SUBSCRIPTION_PLANS.find((p) => p.code === code.trim().toLowerCase());
}

export function generateReferenceCode(): string {
  const randomPart = crypto.randomBytes(3).toString("hex").toUpperCase();
  return `BRP-${randomPart}`;
}

/**
 * Checks if a Pro user's plan_expires_at has passed and downgrades cleanly back to Free.
 */
export async function syncUserPlanExpiration(user: UserRecord): Promise<UserRecord> {
  if (user.plan !== "pro" || !user.planExpiresAt) return user;
  const expiresMs = Date.parse(user.planExpiresAt);
  if (!Number.isFinite(expiresMs) || expiresMs > Date.now()) return user;

  await ensureSchema();
  const sql = getSql();
  const defaultLimit = getDefaultDailyAiLimit();
  await sql`
    UPDATE users
    SET plan = 'free', daily_ai_limit = ${defaultLimit}, plan_expires_at = NULL, updated_at = NOW()
    WHERE id = ${user.id}
  `;
  await sql`
    UPDATE subscriptions
    SET status = 'expired', updated_at = NOW()
    WHERE user_id = ${user.id} AND status = 'active' AND expires_at <= NOW()
  `;

  return {
    ...user,
    plan: "free",
    dailyAiLimit: defaultLimit,
    planExpiresAt: null,
  };
}

export async function getSubscriptionOverview(user: UserRecord) {
  const freshUser = await syncUserPlanExpiration(user);
  await ensureSchema();
  const sql = getSql();

  const subs = await sql`
    SELECT id, plan_code, status, amount_idr, payment_method, reference_code, starts_at, expires_at, created_at
    FROM subscriptions
    WHERE user_id = ${freshUser.id}
    ORDER BY created_at DESC
    LIMIT 10
  `;

  const hasUsedTrial = subs.some(
    (row) => String((row as Record<string, unknown>).payment_method ?? "") === "trial"
  );
  const activeSub =
    subs.find((row) => String((row as Record<string, unknown>).status ?? "") === "active") ?? null;
  const pendingSub =
    subs.find((row) => String((row as Record<string, unknown>).status ?? "") === "pending") ?? null;

  return {
    user: freshUser,
    canClaimTrial: freshUser.plan !== "pro" && !hasUsedTrial,
    trialDays: TRIAL_DURATION_DAYS,
    plans: SUBSCRIPTION_PLANS,
    activeSubscription: activeSub ? mapSubscriptionRow(activeSub as Record<string, unknown>) : null,
    pendingSubscription: pendingSub ? mapSubscriptionRow(pendingSub as Record<string, unknown>) : null,
  };
}

function mapSubscriptionRow(row: Record<string, unknown>) {
  return {
    id: String(row.id),
    planCode: String(row.plan_code),
    status: String(row.status),
    amountIdr: Number(row.amount_idr ?? 0),
    paymentMethod: row.payment_method ? String(row.payment_method) : null,
    referenceCode: row.reference_code ? String(row.reference_code) : null,
    startsAt: row.starts_at ? new Date(String(row.starts_at)).toISOString() : null,
    expiresAt: row.expires_at ? new Date(String(row.expires_at)).toISOString() : null,
    createdAt: row.created_at ? new Date(String(row.created_at)).toISOString() : null,
  };
}
