package com.bagirata.app.model

import java.util.Calendar
import java.util.UUID

/**
 * Persisted record of a split-bill transaction so users can review past bills,
 * view overview totals, and continue sending WhatsApp bills to any unsent friends.
 */
data class TransactionRecord(
  val id: String = UUID.randomUUID().toString(),
  val billTitle: String,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
  val items: List<BillItem>,
  val people: List<Person>,
  val extras: BillExtras = BillExtras(),
) {
  val itemsSubtotal: Long
    get() = items.sumOf { it.totalPrice }

  val grandTotal: Long
    get() = (itemsSubtotal + extras.taxAmount + extras.serviceAmount - extras.discountAmount).coerceAtLeast(0L)

  val sentCount: Int
    get() = people.count { it.isSent }

  val isAllSent: Boolean
    get() = people.isNotEmpty() && sentCount == people.size
}

data class TransactionOverviewSummary(
  val totalTransactions: Int = 0,
  val totalNominal: Long = 0L,
  val averagePerTransaction: Long = 0L,
  val thisMonthTransactions: Int = 0,
  val thisMonthNominal: Long = 0L,
  val totalBillRecipients: Int = 0,
  val totalSentRecipients: Int = 0,
) {
  val pendingRecipients: Int
    get() = (totalBillRecipients - totalSentRecipients).coerceAtLeast(0)

  val sentProgressFraction: Float
    get() = if (totalBillRecipients > 0) totalSentRecipients.toFloat() / totalBillRecipients.toFloat() else 0f
}

object TransactionOverviewCalculator {
  fun calculate(
    records: List<TransactionRecord>,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): TransactionOverviewSummary {
    if (records.isEmpty()) return TransactionOverviewSummary()

    val nowCal = Calendar.getInstance().apply { timeInMillis = nowEpochMs }
    val currentYear = nowCal.get(Calendar.YEAR)
    val currentMonth = nowCal.get(Calendar.MONTH)

    var totalNominal = 0L
    var thisMonthCount = 0
    var thisMonthNominal = 0L
    var totalRecipients = 0
    var totalSent = 0

    for (record in records) {
      val amount = record.grandTotal
      totalNominal += amount
      totalRecipients += record.people.size
      totalSent += record.sentCount

      val recCal = Calendar.getInstance().apply { timeInMillis = record.createdAtEpochMs }
      if (recCal.get(Calendar.YEAR) == currentYear && recCal.get(Calendar.MONTH) == currentMonth) {
        thisMonthCount++
        thisMonthNominal += amount
      }
    }

    return TransactionOverviewSummary(
      totalTransactions = records.size,
      totalNominal = totalNominal,
      averagePerTransaction = totalNominal / records.size,
      thisMonthTransactions = thisMonthCount,
      thisMonthNominal = thisMonthNominal,
      totalBillRecipients = totalRecipients,
      totalSentRecipients = totalSent,
    )
  }
}
