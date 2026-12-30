package com.bagirata.app.model

import java.util.UUID

// MARK: - Payment Profile (Rekening / E-Wallet & QRIS)

data class PaymentAccount(
  val id: String = UUID.randomUUID().toString(),
  val provider: String, // e.g., BCA, Mandiri, GoPay, OVO, DANA, SeaBank
  val accountNumber: String,
  val accountHolder: String,
  val isEnabled: Boolean = true,
)

data class PaymentProfile(
  val accounts: List<PaymentAccount> = emptyList(),
  val qrisImagePath: String? = null,
  val includeInWhatsApp: Boolean = true,
) {
  val activeAccounts: List<PaymentAccount>
    get() = accounts.filter { it.isEnabled && it.accountNumber.isNotBlank() }
}

// MARK: - Favorite Friend Circles / Groups

data class FriendCircleMember(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val phoneNumber: String,
)

data class FriendCircle(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val emoji: String = "👥",
  val members: List<FriendCircleMember> = emptyList(),
)

// MARK: - Multi-Payer Trip / Settlement Mode

data class TripExpense(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val amount: Long,
  val paidByPersonId: String,
  val splitAmongPersonIds: Set<String>,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
)

data class TripPersonBalance(
  val person: Person,
  val totalPaid: Long,
  val totalShare: Long,
  val netBalance: Long, // positive = should receive, negative = owes
)

data class SettlementTransfer(
  val fromPerson: Person,
  val toPerson: Person,
  val amount: Long,
)

data class TripSettlementSummary(
  val totalExpenses: Long,
  val balances: List<TripPersonBalance>,
  val transfers: List<SettlementTransfer>,
)

data class TripSession(
  val title: String = "Trip Bareng",
  val people: List<Person> = emptyList(),
  val expenses: List<TripExpense> = emptyList(),
)

// MARK: - Monthly Chart & Top Insights for History Dashboard

data class MonthlySpendingPoint(
  val label: String, // e.g., "Des"
  val yearMonthKey: String, // e.g., "2026-12"
  val totalAmount: Long,
  val transactionCount: Int,
)
