import test from "node:test";
import assert from "node:assert/strict";
import { hashPassword, isValidEmail, signAccessToken, verifyAccessToken, verifyPassword } from "../src/lib/auth";
import { stripJsonCodeFence } from "../src/lib/ai";
import { getWibDateString } from "../src/lib/quota";
import { findPlanByCode, generateReferenceCode, getAllowedVoucherCodes, SUBSCRIPTION_PLANS } from "../src/lib/subscription";

test("password hashing and verification uses scrypt safely", () => {
  const hash = hashPassword("rahasia123");
  assert.ok(hash.startsWith("scrypt$"));
  assert.equal(verifyPassword("rahasia123", hash), true);
  assert.equal(verifyPassword("salah123", hash), false);
  assert.equal(verifyPassword("rahasia123", null), false);
});

test("JWT sign and verify roundtrip works", async () => {
  process.env.JWT_SECRET = "unit-test-secret-at-least-32-chars-long";
  const token = await signAccessToken({
    id: "user-123",
    email: "rizky@example.com",
    name: "Rizky",
    avatarUrl: null,
    plan: "free",
    dailyAiLimit: 30,
    planExpiresAt: null,
    role: "user",
    isActive: true,
    createdAt: new Date().toISOString(),
  });
  const verified = await verifyAccessToken(token);
  assert.equal(verified.userId, "user-123");
});

test("email validation and JSON fence stripping handle edge cases", () => {
  assert.equal(isValidEmail("user@bagirata.app"), true);
  assert.equal(isValidEmail("not-an-email"), false);

  const fenced = 'Berikut JSON:\n```json\n{"merchant":"Sate Khas","items":[]}\n```';
  assert.equal(stripJsonCodeFence(fenced), '{"merchant":"Sate Khas","items":[]}');

  // 2026-12-30T17:30:00Z = 2026-12-31T00:30:00+07:00 (WIB)
  assert.equal(getWibDateString(new Date("2026-12-30T17:30:00Z")), "2026-12-31");
});

test("subscription catalog, voucher codes, and reference generator work", () => {
  assert.equal(SUBSCRIPTION_PLANS.length, 2);
  const monthly = findPlanByCode("pro_monthly");
  assert.equal(monthly?.priceIdr, 29000);
  assert.equal(monthly?.dailyAiLimit, 300);

  const vouchers = getAllowedVoucherCodes();
  assert.equal(vouchers.has("BAGIRATAPRO"), true);

  const ref = generateReferenceCode();
  assert.match(ref, /^BRP-[0-9A-F]{6}$/);
});
