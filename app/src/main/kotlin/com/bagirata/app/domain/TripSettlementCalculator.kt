package com.bagirata.app.domain

import com.bagirata.app.model.Formatters
import com.bagirata.app.model.PaymentProfile
import com.bagirata.app.model.Person
import com.bagirata.app.model.SettlementTransfer
import com.bagirata.app.model.TripExpense
import com.bagirata.app.model.TripPersonBalance
import com.bagirata.app.model.TripSettlementSummary
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Computes minimum-transfer debt settlement for multi-payer trips/events
 * (e.g., A paid dinner, B paid coffee, C paid parking).
 */
object TripSettlementCalculator {

  fun calculate(
    expenses: List<TripExpense>,
    people: List<Person>,
  ): TripSettlementSummary {
    if (people.isEmpty()) {
      return TripSettlementSummary(totalExpenses = 0L, balances = emptyList(), transfers = emptyList())
    }

    val validIds = people.map { it.id }.toSet()
    val paidMap = people.associate { it.id to 0L }.toMutableMap()
    val shareMap = people.associate { it.id to 0L }.toMutableMap()
    var grandTotal = 0L

    for (expense in expenses) {
      if (expense.amount <= 0L) continue
      val payerId = expense.paidByPersonId.takeIf { it in validIds } ?: continue
      val splitIds = expense.splitAmongPersonIds.filter { it in validIds }
      if (splitIds.isEmpty()) continue

      grandTotal += expense.amount
      paidMap[payerId] = (paidMap[payerId] ?: 0L) + expense.amount

      // Distribute exact Rupiah amount across split participants (absorbs any 1-Rp rounding diff cleanly)
      var remaining = expense.amount
      splitIds.forEachIndexed { index, pid ->
        val share =
          if (index == splitIds.lastIndex) {
            remaining
          } else {
            (expense.amount.toDouble() / splitIds.size.toDouble()).roundToLong().coerceAtMost(remaining)
          }
        remaining -= share
        shareMap[pid] = (shareMap[pid] ?: 0L) + share
      }
    }

    val balances =
      people.map { person ->
        val paid = paidMap[person.id] ?: 0L
        val share = shareMap[person.id] ?: 0L
        TripPersonBalance(
          person = person,
          totalPaid = paid,
          totalShare = share,
          netBalance = paid - share,
        )
      }

    // Greedy minimum-transfer matching: largest debtor pays largest creditor
    val debtors =
      balances
        .filter { it.netBalance < -1L }
        .map { it.person to (-it.netBalance) }
        .sortedByDescending { it.second }
        .toMutableList()

    val creditors =
      balances
        .filter { it.netBalance > 1L }
        .map { it.person to it.netBalance }
        .sortedByDescending { it.second }
        .toMutableList()

    val transfers = mutableListOf<SettlementTransfer>()
    var dIdx = 0
    var cIdx = 0

    while (dIdx < debtors.size && cIdx < creditors.size) {
      val (debtor, debtAmount) = debtors[dIdx]
      val (creditor, creditAmount) = creditors[cIdx]
      val transferAmount = min(debtAmount, creditAmount)

      if (transferAmount > 0L) {
        transfers.add(
          SettlementTransfer(
            fromPerson = debtor,
            toPerson = creditor,
            amount = transferAmount,
          )
        )
      }

      val remDebt = debtAmount - transferAmount
      val remCredit = creditAmount - transferAmount

      if (remDebt <= 1L) dIdx++ else debtors[dIdx] = debtor to remDebt
      if (remCredit <= 1L) cIdx++ else creditors[cIdx] = creditor to remCredit
    }

    return TripSettlementSummary(
      totalExpenses = grandTotal,
      balances = balances,
      transfers = transfers,
    )
  }

  fun buildTripSummaryMessage(
    tripTitle: String,
    expenses: List<TripExpense>,
    summary: TripSettlementSummary,
    paymentProfile: PaymentProfile? = null,
  ): String {
    val title = tripTitle.ifBlank { "Trip BagiRata" }
    val sb = StringBuilder()
    sb.appendLine("*Ringkasan Multi-Talangan: $title*")
    sb.appendLine("Total Pengeluaran: *${Formatters.formatRupiah(summary.totalExpenses)}* (${expenses.size} pos)")
    sb.appendLine()

    if (summary.transfers.isEmpty()) {
      sb.appendLine("✅ Semua saldo sudah impas, tidak ada transfer yang diperlukan!")
    } else {
      sb.appendLine("*Instruksi Transfer (Paling Ringkas):*")
      for (t in summary.transfers) {
        sb.appendLine("• ${t.fromPerson.name} ➔ *${t.toPerson.name}*: *${Formatters.formatRupiah(t.amount)}*")
      }
    }

    if (paymentProfile != null && paymentProfile.includeInWhatsApp && paymentProfile.activeAccounts.isNotEmpty()) {
      sb.appendLine()
      sb.appendLine("💳 *Info Rekening:*")
      for (acc in paymentProfile.activeAccounts) {
        val holder = acc.accountHolder.takeIf { it.isNotBlank() }?.let { " (a.n. $it)" }.orEmpty()
        sb.appendLine("• ${acc.provider}: ${acc.accountNumber}$holder")
      }
    }

    sb.appendLine()
    sb.append("Dihitung otomatis via BagiRata")
    return sb.toString()
  }

  fun buildSingleTransferMessage(
    tripTitle: String,
    transfer: SettlementTransfer,
  ): String {
    val title = tripTitle.ifBlank { "Trip BagiRata" }
    return buildString {
      appendLine("Halo ${transfer.fromPerson.name}! Ini hasil hitung patungan *$title*:")
      appendLine()
      appendLine("Silakan transfer sebesar *${Formatters.formatRupiah(transfer.amount)}* ke *${transfer.toPerson.name}* ya 🙏")
      appendLine()
      append("Dihitung via BagiRata")
    }
  }
}
