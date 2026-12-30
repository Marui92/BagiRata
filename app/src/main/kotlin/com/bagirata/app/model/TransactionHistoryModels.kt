package com.bagirata.app.model

import com.bagirata.app.domain.BillCalculator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Persisted record of a split-bill transaction so users can review past bills,
 * track paid/unpaid receivables, view monthly statistics, and send reminders.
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

  val paidCount: Int
    get() = people.count { it.isPaid }

  val isAllSent: Boolean
    get() = people.isNotEmpty() && sentCount == people.size

  val isAllPaid: Boolean
    get() = people.isNotEmpty() && paidCount == people.size

  val unpaidAmount: Long
    get() {
      val summaries = BillCalculator.calculatePersonSummaries(items, people, extras)
      return summaries.filter { !it.person.isPaid }.sumOf { it.grandTotal }
    }
}

data class TransactionOverviewSummary(
  val totalTransactions: Int = 0,
  val totalNominal: Long = 0L,
  val averagePerTransaction: Long = 0L,
  val thisMonthTransactions: Int = 0,
  val thisMonthNominal: Long = 0L,
  val totalBillRecipients: Int = 0,
  val totalSentRecipients: Int = 0,
  val totalPaidRecipients: Int = 0,
  val totalUnpaidNominal: Long = 0L,
  val totalPaidNominal: Long = 0L,
  val topMerchant: String? = null,
  val topFriend: String? = null,
  val monthlyTrend: List<MonthlySpendingPoint> = emptyList(),
) {
  val pendingRecipients: Int
    get() = (totalBillRecipients - totalSentRecipients).coerceAtLeast(0)

  val unpaidRecipients: Int
    get() = (totalBillRecipients - totalPaidRecipients).coerceAtLeast(0)

  val sentProgressFraction: Float
    get() = if (totalBillRecipients > 0) totalSentRecipients.toFloat() / totalBillRecipients.toFloat() else 0f

  val paidProgressFraction: Float
    get() = if (totalBillRecipients > 0) totalPaidRecipients.toFloat() / totalBillRecipients.toFloat() else 0f
}

object TransactionOverviewCalculator {
  fun calculate(
    records: List<TransactionRecord>,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): TransactionOverviewSummary {
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowEpochMs }
    val currentYear = nowCal.get(Calendar.YEAR)
    val currentMonth = nowCal.get(Calendar.MONTH)

    // Prepare last 6 months buckets for monthly spending chart
    val monthFmt = SimpleDateFormat("MMM", Locale.forLanguageTag("id-ID"))
    val keyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
    val monthBuckets = LinkedHashMap<String, Triple<String, Long, Int>>()
    for (offset in 5 downTo 0) {
      val cal = Calendar.getInstance().apply {
        timeInMillis = nowEpochMs
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, -offset)
      }
      val key = keyFmt.format(Date(cal.timeInMillis))
      val label = monthFmt.format(Date(cal.timeInMillis))
      monthBuckets[key] = Triple(label, 0L, 0)
    }

    if (records.isEmpty()) {
      return TransactionOverviewSummary(
        monthlyTrend = monthBuckets.map { (k, v) -> MonthlySpendingPoint(v.first, k, v.second, v.third) },
      )
    }

    var totalNominal = 0L
    var thisMonthCount = 0
    var thisMonthNominal = 0L
    var totalRecipients = 0
    var totalSent = 0
    var totalPaid = 0
    var totalUnpaidNominal = 0L
    var totalPaidNominal = 0L
    val merchantFreq = mutableMapOf<String, Int>()
    val friendFreq = mutableMapOf<String, Int>()

    for (record in records) {
      val amount = record.grandTotal
      totalNominal += amount
      totalRecipients += record.people.size
      totalSent += record.sentCount
      totalPaid += record.paidCount

      val unpaid = record.unpaidAmount
      totalUnpaidNominal += unpaid
      totalPaidNominal += (amount - unpaid).coerceAtLeast(0L)

      val cleanTitle = record.billTitle.trim()
      if (cleanTitle.isNotBlank()) {
        merchantFreq[cleanTitle] = (merchantFreq[cleanTitle] ?: 0) + 1
      }
      for (p in record.people) {
        val cleanName = p.name.trim()
        if (cleanName.isNotBlank()) {
          friendFreq[cleanName] = (friendFreq[cleanName] ?: 0) + 1
        }
      }

      val recCal = Calendar.getInstance().apply { timeInMillis = record.createdAtEpochMs }
      if (recCal.get(Calendar.YEAR) == currentYear && recCal.get(Calendar.MONTH) == currentMonth) {
        thisMonthCount++
        thisMonthNominal += amount
      }

      val ymKey = keyFmt.format(Date(record.createdAtEpochMs))
      monthBuckets[ymKey]?.let { existing ->
        monthBuckets[ymKey] = Triple(existing.first, existing.second + amount, existing.third + 1)
      }
    }

    val topMerchant = merchantFreq.maxByOrNull { it.value }?.key
    val topFriend = friendFreq.maxByOrNull { it.value }?.key

    return TransactionOverviewSummary(
      totalTransactions = records.size,
      totalNominal = totalNominal,
      averagePerTransaction = totalNominal / records.size,
      thisMonthTransactions = thisMonthCount,
      thisMonthNominal = thisMonthNominal,
      totalBillRecipients = totalRecipients,
      totalSentRecipients = totalSent,
      totalPaidRecipients = totalPaid,
      totalUnpaidNominal = totalUnpaidNominal,
      totalPaidNominal = totalPaidNominal,
      topMerchant = topMerchant,
      topFriend = topFriend,
      monthlyTrend = monthBuckets.map { (k, v) -> MonthlySpendingPoint(v.first, k, v.second, v.third) },
    )
  }
}
