"use client";

import React, { useState } from "react";

export interface SharedBillPerson {
  id: string;
  name: string;
  isPaid: boolean;
  selfReportedPaid?: boolean;
  subtotal: number;
  taxShare: number;
  serviceShare: number;
  discountShare: number;
  grandTotal: number;
  items: Array<{ name: string; quantity: number; splitCount: number; amount: number }>;
  narrative?: string;
}

export interface SharedBillPaymentAccount {
  provider: string;
  accountNumber: string;
  accountHolder?: string;
}

export interface SharedBillPayload {
  grandTotal: number;
  subtotal: number;
  taxAmount: number;
  serviceAmount: number;
  discountAmount: number;
  people: SharedBillPerson[];
  paymentAccounts?: SharedBillPaymentAccount[];
  qrisBase64?: string | null;
}

function fmtRp(n: number): string {
  return `Rp ${new Intl.NumberFormat("id-ID").format(Math.max(0, Math.round(n)))}`;
}

export default function BillViewerClient({
  code,
  billTitle,
  initialPayload,
  updatedAt,
}: {
  code: string;
  billTitle: string;
  initialPayload: SharedBillPayload;
  updatedAt: string | null;
}) {
  const [payload, setPayload] = useState<SharedBillPayload>(initialPayload);
  const [copiedKey, setCopiedKey] = useState<string>("");
  const [busyPersonId, setBusyPersonId] = useState<string | null>(null);

  const paidCount = payload.people.filter((p) => p.isPaid).length;
  const totalPeople = payload.people.length;
  const progressPct = totalPeople > 0 ? Math.round((paidCount / totalPeople) * 100) : 0;

  const copyText = async (text: string, key: string) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedKey(key);
      setTimeout(() => setCopiedKey(""), 2200);
    } catch {
      // ignore
    }
  };

  const togglePaid = async (person: SharedBillPerson) => {
    setBusyPersonId(person.id);
    try {
      const res = await fetch(`/api/bills/${encodeURIComponent(code)}/confirm-paid`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ personId: person.id, isPaid: !person.isPaid }),
      });
      if (res.ok) {
        const data = await res.json();
        if (data.payload) setPayload(data.payload);
      }
    } finally {
      setBusyPersonId(null);
    }
  };

  return (
    <div
      style={{
        minHeight: "100vh",
        background: "linear-gradient(180deg, #F0F9FF 0%, #F3F6FB 45%, #FFF8F2 100%)",
        padding: "20px 14px 48px",
      }}
    >
      <div style={{ maxWidth: 520, margin: "0 auto", display: "grid", gap: 14 }}>
        {/* Header Hero */}
        <div
          style={{
            borderRadius: 24,
            padding: 22,
            color: "#FFFFFF",
            background: "linear-gradient(135deg, #0369A1 0%, #0284C7 60%, #F97316 100%)",
            boxShadow: "0 10px 28px rgba(2, 132, 199, 0.22)",
          }}
        >
          <div style={{ fontSize: 11, fontWeight: 800, letterSpacing: 1, opacity: 0.9 }}>
            BAGIRATA • RINCIAN PATUNGAN
          </div>
          <h1 style={{ margin: "6px 0 4px", fontSize: 24, fontWeight: 800 }}>{billTitle}</h1>
          <div style={{ fontSize: 28, fontWeight: 900, marginTop: 8 }}>{fmtRp(payload.grandTotal)}</div>
          <div style={{ fontSize: 12, opacity: 0.9, marginTop: 4 }}>
            Subtotal {fmtRp(payload.subtotal)}
            {payload.taxAmount > 0 ? ` • Pajak ${fmtRp(payload.taxAmount)}` : ""}
            {payload.serviceAmount > 0 ? ` • Service ${fmtRp(payload.serviceAmount)}` : ""}
            {payload.discountAmount > 0 ? ` • Diskon -${fmtRp(payload.discountAmount)}` : ""}
          </div>

          <div style={{ marginTop: 14 }}>
            <div style={{ display: "flex", justifyContent: "space-between", fontSize: 12, fontWeight: 700, marginBottom: 6 }}>
              <span>Status Pelunasan</span>
              <span>{paidCount} / {totalPeople} Lunas ({progressPct}%)</span>
            </div>
            <div style={{ height: 8, borderRadius: 99, background: "rgba(255,255,255,0.28)", overflow: "hidden" }}>
              <div style={{ height: "100%", width: `${progressPct}%`, background: "#FFFFFF", borderRadius: 99 }} />
            </div>
          </div>
        </div>

        {/* Payment Accounts & QRIS */}
        {((payload.paymentAccounts && payload.paymentAccounts.length > 0) || payload.qrisBase64) && (
          <div style={boxStyle}>
            <h2 style={{ margin: "0 0 10px", fontSize: 15, fontWeight: 800, color: "#0F172A" }}>
              Tujuan Transfer / QRIS
            </h2>
            <div style={{ display: "grid", gap: 8 }}>
              {(payload.paymentAccounts ?? []).map((acc, idx) => (
                <div
                  key={`${acc.provider}-${acc.accountNumber}-${idx}`}
                  style={{
                    display: "flex",
                    alignItems: "center",
                    justifyContent: "space-between",
                    gap: 10,
                    padding: "10px 12px",
                    borderRadius: 14,
                    background: "#F8FAFC",
                    border: "1px solid #E2E8F0",
                  }}
                >
                  <div>
                    <div style={{ fontWeight: 800, fontSize: 14, color: "#0F172A" }}>
                      {acc.provider} • {acc.accountNumber}
                    </div>
                    {acc.accountHolder && (
                      <div style={{ fontSize: 12, color: "#64748B" }}>a.n. {acc.accountHolder}</div>
                    )}
                  </div>
                  <button
                    onClick={() => copyText(acc.accountNumber, `${idx}`)}
                    style={{
                      padding: "7px 12px",
                      borderRadius: 10,
                      border: "none",
                      background: copiedKey === `${idx}` ? "#DCFCE7" : "#E0F2FE",
                      color: copiedKey === `${idx}` ? "#15803D" : "#0369A1",
                      fontWeight: 700,
                      fontSize: 12,
                      cursor: "pointer",
                    }}
                  >
                    {copiedKey === `${idx}` ? "Tersalin!" : "Salin"}
                  </button>
                </div>
              ))}
            </div>

            {payload.qrisBase64 && (
              <div style={{ marginTop: 12, textAlign: "center" }}>
                <img
                  src={payload.qrisBase64.startsWith("data:") ? payload.qrisBase64 : `data:image/jpeg;base64,${payload.qrisBase64}`}
                  alt="QRIS Pembayaran"
                  style={{ maxWidth: 260, width: "100%", borderRadius: 14, border: "1px solid #E2E8F0" }}
                />
              </div>
            )}
          </div>
        )}

        {/* Per-Person Breakdown */}
        {payload.people.map((person) => (
          <div
            key={person.id}
            style={{
              ...boxStyle,
              border: person.isPaid ? "1.5px solid #86EFAC" : "1px solid #E2E8F0",
            }}
          >
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 10 }}>
              <div>
                <div style={{ fontSize: 16, fontWeight: 800, color: "#0F172A" }}>{person.name}</div>
                <span
                  style={{
                    display: "inline-block",
                    marginTop: 4,
                    padding: "2px 8px",
                    borderRadius: 99,
                    fontSize: 11,
                    fontWeight: 700,
                    background: person.isPaid ? "#DCFCE7" : "#FEF3C7",
                    color: person.isPaid ? "#15803D" : "#B45309",
                  }}
                >
                  {person.isPaid ? "✓ Lunas" : "Belum Bayar"}
                </span>
              </div>
              <div style={{ fontSize: 18, fontWeight: 900, color: "#0284C7" }}>{fmtRp(person.grandTotal)}</div>
            </div>

            <div style={{ marginTop: 12, display: "grid", gap: 6, borderTop: "1px solid #F1F5F9", paddingTop: 10 }}>
              {person.items.map((item, idx) => (
                <div key={`${item.name}-${idx}`} style={{ display: "flex", justifyContent: "space-between", fontSize: 13 }}>
                  <span style={{ color: "#334155" }}>
                    {item.quantity}x {item.name}
                    {item.splitCount > 1 ? ` (1/${item.splitCount})` : ""}
                  </span>
                  <span style={{ fontWeight: 600, color: "#0F172A" }}>{fmtRp(item.amount)}</span>
                </div>
              ))}
              {person.taxShare > 0 && (
                <div style={{ display: "flex", justifyContent: "space-between", fontSize: 12, color: "#64748B" }}>
                  <span>Pajak (proporsional)</span>
                  <span>+{fmtRp(person.taxShare)}</span>
                </div>
              )}
              {person.serviceShare > 0 && (
                <div style={{ display: "flex", justifyContent: "space-between", fontSize: 12, color: "#64748B" }}>
                  <span>Service (proporsional)</span>
                  <span>+{fmtRp(person.serviceShare)}</span>
                </div>
              )}
              {person.discountShare > 0 && (
                <div style={{ display: "flex", justifyContent: "space-between", fontSize: 12, color: "#15803D" }}>
                  <span>Diskon (proporsional)</span>
                  <span>-{fmtRp(person.discountShare)}</span>
                </div>
              )}
            </div>

            {person.narrative && (
              <div
                style={{
                  marginTop: 10,
                  padding: "9px 12px",
                  borderRadius: 12,
                  background: "#FFF4EC",
                  color: "#9A3412",
                  fontSize: 12,
                  lineHeight: 1.5,
                }}
              >
                {person.narrative}
              </div>
            )}

            <button
              onClick={() => togglePaid(person)}
              disabled={busyPersonId === person.id}
              style={{
                marginTop: 12,
                width: "100%",
                padding: "10px 14px",
                borderRadius: 12,
                border: person.isPaid ? "1px solid #CBD5E1" : "none",
                background: person.isPaid ? "#FFFFFF" : "#16A34A",
                color: person.isPaid ? "#475569" : "#FFFFFF",
                fontWeight: 700,
                fontSize: 13,
                cursor: "pointer",
              }}
            >
              {busyPersonId === person.id
                ? "Menyimpan..."
                : person.isPaid
                  ? "Batalkan Tanda Lunas"
                  : "✓ Tandai Saya Sudah Bayar"}
            </button>
          </div>
        ))}

        <div style={{ textAlign: "center", fontSize: 12, color: "#94A3B8", marginTop: 4 }}>
          Dibuat dengan <strong>BagiRata</strong>
          {updatedAt ? ` • Diperbarui ${updatedAt.slice(0, 16).replace("T", " ")}` : ""}
        </div>
      </div>
    </div>
  );
}

const boxStyle: React.CSSProperties = {
  background: "#FFFFFF",
  borderRadius: 20,
  padding: 18,
  boxShadow: "0 4px 18px rgba(15, 23, 42, 0.05)",
  border: "1px solid #E2E8F0",
};
