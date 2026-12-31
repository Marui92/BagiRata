import { hashPassword, mapUserRow, requireAuthUser, verifyPassword } from "@/lib/auth";
import { ensureSchema, getSql } from "@/lib/db";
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

export async function PATCH(request: Request) {
  const user = await requireAuthUser(request);
  if (!user) {
    return jsonError("Unauthorized", 401);
  }

  try {
    const body = (await request.json()) as {
      name?: string;
      currentPassword?: string;
      newPassword?: string;
    };

    await ensureSchema();
    const sql = getSql();

    const nextName = body.name !== undefined ? body.name.trim() : user.name;
    if (nextName.length < 2) {
      return jsonError("Nama minimal 2 karakter.", 400);
    }

    let nextPasswordHash: string | null = null;
    if (body.newPassword !== undefined && body.newPassword.length > 0) {
      if (body.newPassword.length < 6) {
        return jsonError("Password baru minimal 6 karakter.", 400);
      }
      const existingRows = await sql`
        SELECT password_hash FROM users WHERE id = ${user.id} LIMIT 1
      `;
      const existingHash = existingRows[0]
        ? ((existingRows[0] as Record<string, unknown>).password_hash as string | null)
        : null;
      if (existingHash && !verifyPassword(body.currentPassword ?? "", existingHash)) {
        return jsonError("Password saat ini tidak sesuai.", 400);
      }
      nextPasswordHash = hashPassword(body.newPassword);
    }

    const updatedRows = nextPasswordHash
      ? await sql`
          UPDATE users
          SET name = ${nextName}, password_hash = ${nextPasswordHash}, updated_at = NOW()
          WHERE id = ${user.id}
          RETURNING id, email, name, avatar_url, plan, daily_ai_limit, plan_expires_at, role, is_active, created_at
        `
      : await sql`
          UPDATE users
          SET name = ${nextName}, updated_at = NOW()
          WHERE id = ${user.id}
          RETURNING id, email, name, avatar_url, plan, daily_ai_limit, plan_expires_at, role, is_active, created_at
        `;

    const updatedUser = mapUserRow(updatedRows[0] as Record<string, unknown>);
    const quota = await getUserQuota(updatedUser);
    return jsonOk({
      message: "Profil akun berhasil diperbarui.",
      user: updatedUser,
      quota,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memperbarui profil.";
    return jsonError(message, 500);
  }
}

export async function DELETE(request: Request) {
  const user = await requireAuthUser(request);
  if (!user) {
    return jsonError("Unauthorized", 401);
  }

  try {
    await ensureSchema();
    const sql = getSql();
    await sql`DELETE FROM users WHERE id = ${user.id}`;
    return jsonOk({ deleted: true, message: "Akun dan seluruh data cloud Anda telah dihapus permanen." });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal menghapus akun.";
    return jsonError(message, 500);
  }
}
