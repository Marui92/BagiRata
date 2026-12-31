import { requireAdminSession } from "@/lib/admin";
import AdminCmsClient from "./AdminCmsClient";

export const dynamic = "force-dynamic";

export default async function AdminPage() {
  const admin = await requireAdminSession();
  return <AdminCmsClient initialAuthenticated={Boolean(admin)} initialAdminLabel={admin?.label ?? ""} />;
}
