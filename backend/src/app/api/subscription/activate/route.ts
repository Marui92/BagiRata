import crypto from "node:crypto";
import { mapUserRow, requireAuthUser } from "@/lib/auth";
import { ensureSchema, getSql } from "@/lib/db";
import { corsPreflight, jsonError, jsonOk } from "@/lib/http";
import { getUserQuota } from "@/lib/quota";
import {
  findPlanByCode,
  generateReferenceCode,
  getAllowedVoucherCodes,
  getSubscriptionOverview,
  TRIAL_DAILY_AI_LIMIT,
  TRIAL_DURATION_DAYS,
  VOUCHER_DAILY_AI_LIMIT,
  VOUCHER_DURATION_DAYS,
} from "@/lib/subscription";

export async function OPTIONS() {
  return corsPreflight();
}

export async function POST(request: Request) {
  const user = await requireAuthUser(request);
  if (!user) return jsonError("Silakan login terlebih dulu.", 401);

  try {
    const body = (await request.json()) as {
      action?: "trial" | "redeem" | "request_upgrade";
      planCode?: string;
      voucherCode?: string;
    };

    await ensureSchema();
    const sql = getSql();
    const action = body.action;

    if (action === "trial") {
      if (user.plan === "pro") {
        return jsonError("Akun Anda sudah berstatus BagiRata Pro.", 400);
      }

      const prevTrials = await sql`
        SELECT id FROM subscriptions
        WHERE user_id = ${user.id} AND payment_method = 'trial'
        LIMIT 1
      `;
      if (prevTrials.length > 0) {
        return jsonError("Uji coba gratis 7 hari sudah pernah diklaim pada akun ini.", 409);
      }

      const now = new Date();
      const expiresAt = new Date(now.getTime() + TRIAL_DURATION_DAYS * 24 * 60 * 60 * 1000);
      const subId = crypto.randomUUID();
      const refCode = generateReferenceCode();

      await sql`
        INSERT INTO subscriptions (id, user_id, plan_code, status, amount_idr, payment_method, reference_code, starts_at, expires_at)
        VALUES (${subId}, ${user.id}, 'pro_trial', 'active', 0, 'trial', ${refCode}, ${now.toISOString()}::timestamptz, ${expiresAt.toISOString()}::timestamptz)
      `;

      const updatedRows = await sql`
        UPDATE users
        SET plan = 'pro', daily_ai_limit = ${TRIAL_DAILY_AI_LIMIT}, plan_expires_at = ${expiresAt.toISOString()}::timestamptz, updated_at = NOW()
        WHERE id = ${user.id}
        RETURNING id, email, name, avatar_url, plan, daily_ai_limit, plan_expires_at, created_at
      `;

      const updatedUser = mapUserRow(updatedRows[0] as Record<string, unknown>);
      const overview = await getSubscriptionOverview(updatedUser);
      const quota = await getUserQuota(updatedUser);

      return jsonOk({
        activated: true,
        message: `Selamat! BagiRata Pro aktif gratis selama ${TRIAL_DURATION_DAYS} hari (${TRIAL_DAILY_AI_LIMIT} AI request/hari).`,
        referenceCode: refCode,
        ...overview,
        quota,
      });
    }

    if (action === "redeem") {
      const code = (body.voucherCode ?? "").trim().toUpperCase();
      if (!code) {
        return jsonError("Masukkan kode voucher terlebih dulu.", 400);
      }
      const allowedCodes = getAllowedVoucherCodes();
      if (!allowedCodes.has(code)) {
        return jsonError("Kode voucher tidak valid atau sudah kedaluwarsa.", 400);
      }

      const alreadyRedeemed = await sql`
        SELECT id FROM subscriptions
        WHERE user_id = ${user.id} AND voucher_code = ${code}
        LIMIT 1
      `;
      if (alreadyRedeemed.length > 0) {
        return jsonError(`Kode voucher ${code} sudah pernah digunakan pada akun ini.`, 409);
      }

      const baseStart =
        user.planExpiresAt && Date.parse(user.planExpiresAt) > Date.now()
          ? new Date(user.planExpiresAt)
          : new Date();
      const expiresAt = new Date(baseStart.getTime() + VOUCHER_DURATION_DAYS * 24 * 60 * 60 * 1000);
      const subId = crypto.randomUUID();
      const refCode = generateReferenceCode();

      await sql`
        INSERT INTO subscriptions (id, user_id, plan_code, status, amount_idr, payment_method, voucher_code, reference_code, starts_at, expires_at)
        VALUES (${subId}, ${user.id}, 'pro_monthly', 'active', 0, 'voucher', ${code}, ${refCode}, NOW(), ${expiresAt.toISOString()}::timestamptz)
      `;

      const updatedRows = await sql`
        UPDATE users
        SET plan = 'pro', daily_ai_limit = ${VOUCHER_DAILY_AI_LIMIT}, plan_expires_at = ${expiresAt.toISOString()}::timestamptz, updated_at = NOW()
        WHERE id = ${user.id}
        RETURNING id, email, name, avatar_url, plan, daily_ai_limit, plan_expires_at, created_at
      `;

      const updatedUser = mapUserRow(updatedRows[0] as Record<string, unknown>);
      const overview = await getSubscriptionOverview(updatedUser);
      const quota = await getUserQuota(updatedUser);

      return jsonOk({
        activated: true,
        message: `Voucher ${code} berhasil ditukar! BagiRata Pro aktif selama ${VOUCHER_DURATION_DAYS} hari.`,
        referenceCode: refCode,
        ...overview,
        quota,
      });
    }

    if (action === "request_upgrade") {
      const plan = findPlanByCode(body.planCode ?? "");
      if (!plan) {
        return jsonError("Paket langganan tidak ditemukan.", 400);
      }

      const subId = crypto.randomUUID();
      const refCode = generateReferenceCode();

      await sql`
        INSERT INTO subscriptions (id, user_id, plan_code, status, amount_idr, payment_method, reference_code)
        VALUES (${subId}, ${user.id}, ${plan.code}, 'pending', ${plan.priceIdr}, 'qris_manual', ${refCode})
      `;

      const overview = await getSubscriptionOverview(user);
      const quota = await getUserQuota(user);

      return jsonOk({
        activated: false,
        pending: true,
        referenceCode: refCode,
        planName: plan.name,
        amountIdr: plan.priceIdr,
        message: `Permintaan upgrade ${plan.name} (Rp ${plan.priceIdr.toLocaleString("id-ID")}) dicatat dengan kode ${refCode}. Selesaikan pembayaran atau tukar kode voucher untuk aktivasi instan.`,
        ...overview,
        quota,
      });
    }

    return jsonError("Aksi langganan tidak dikenali.", 400);
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memproses langganan.";
    return jsonError(message, 500);
  }
}
