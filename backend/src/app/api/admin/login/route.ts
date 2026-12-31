import { NextResponse } from "next/server";
import { ADMIN_COOKIE_NAME, isUserAdmin, signAdminSessionToken, verifyAdminSecret } from "@/lib/admin";
import { mapUserRow, normalizeEmail, verifyPassword } from "@/lib/auth";
import { ensureSchema, getSql } from "@/lib/db";
import { checkRateLimit } from "@/lib/rateLimit";

export async function POST(request: Request) {
  try {
    const rl = await checkRateLimit(request, "admin-login", 15, 900);
    if (!rl.allowed) {
      return NextResponse.json({ error: "Terlalu banyak percobaan login admin." }, { status: 429 });
    }

    const body = (await request.json()) as {
      email?: string;
      password?: string;
      adminSecret?: string;
    };

    let subject = "";
    let label = "";

    if (body.adminSecret?.trim()) {
      if (!verifyAdminSecret(body.adminSecret)) {
        return NextResponse.json({ error: "Admin Secret tidak valid." }, { status: 401 });
      }
      subject = "secret-admin";
      label = "Super Admin (Secret)";
    } else {
      const email = normalizeEmail(body.email ?? "");
      const password = body.password ?? "";
      if (!email || !password) {
        return NextResponse.json({ error: "Masukkan Email & Password admin atau Admin Secret." }, { status: 400 });
      }
      await ensureSchema();
      const sql = getSql();
      const rows = await sql`
        SELECT id, email, name, password_hash, avatar_url, plan, daily_ai_limit, plan_expires_at, role, is_active, created_at
        FROM users
        WHERE email = ${email}
        LIMIT 1
      `;
      if (rows.length === 0) {
        return NextResponse.json({ error: "Email atau password admin salah." }, { status: 401 });
      }
      const row = rows[0] as Record<string, unknown>;
      const user = mapUserRow(row);
      const storedHash = row.password_hash ? String(row.password_hash) : null;
      if (!verifyPassword(password, storedHash)) {
        return NextResponse.json({ error: "Email atau password admin salah." }, { status: 401 });
      }
      if (!isUserAdmin(user)) {
        return NextResponse.json({ error: "Akun ini tidak memiliki hak akses Admin CMS." }, { status: 403 });
      }
      subject = user.id;
      label = `${user.name} (${user.email})`;
    }

    const sessionToken = await signAdminSessionToken(subject, label);
    const response = NextResponse.json({ ok: true, admin: { subject, label } });
    response.cookies.set(ADMIN_COOKIE_NAME, sessionToken, {
      httpOnly: true,
      secure: process.env.NODE_ENV === "production",
      sameSite: "lax",
      path: "/",
      maxAge: 7 * 24 * 60 * 60,
    });
    return response;
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal login Admin.";
    return NextResponse.json({ error: message }, { status: 500 });
  }
}
