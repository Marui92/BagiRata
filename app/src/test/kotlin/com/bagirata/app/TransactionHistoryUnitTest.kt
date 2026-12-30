package com.bagirata.app

import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.BillItem
import com.bagirata.app.model.Person
import com.bagirata.app.model.TransactionOverviewCalculator
import com.bagirata.app.model.TransactionRecord
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionHistoryUnitTest {

  @Test
  fun overviewCalculator_aggregatesTotalsMonthlyStatsAndSentProgress() {
    val dec2026 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 31, 12, 0, 0) }.timeInMillis
    val nov2026 = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 15, 19, 0, 0) }.timeInMillis

    val rec1 =
      TransactionRecord(
        id = "tx1",
        billTitle = "Sate Pak Manto",
        createdAtEpochMs = dec2026,
        items = listOf(BillItem(name = "Sate Kambing", quantity = 2, totalPrice = 140000L, assignedPersonIds = setOf("p1", "p2"))),
        people =
          listOf(
            Person(id = "p1", name = "Budi", phoneNumber = "08111", isSent = true, sentAtEpochMs = dec2026),
            Person(id = "p2", name = "Ani", phoneNumber = "08222", isSent = false),
          ),
        extras = BillExtras(taxAmount = 14000L),
      )

    val rec2 =
      TransactionRecord(
        id = "tx2",
        billTitle = "Warung Kopi",
        createdAtEpochMs = nov2026,
        items = listOf(BillItem(name = "Kopi Susu", quantity = 2, totalPrice = 56000L, assignedPersonIds = setOf("p3", "p4"))),
        people =
          listOf(
            Person(id = "p3", name = "Reza", phoneNumber = "08333", isSent = true, sentAtEpochMs = nov2026),
            Person(id = "p4", name = "Dina", phoneNumber = "08444", isSent = true, sentAtEpochMs = nov2026),
          ),
        extras = BillExtras(taxAmount = 0L),
      )

    assertEquals(154000L, rec1.grandTotal)
    assertFalse(rec1.isAllSent)
    assertEquals(56000L, rec2.grandTotal)
    assertTrue(rec2.isAllSent)

    val overview = TransactionOverviewCalculator.calculate(listOf(rec1, rec2), nowEpochMs = dec2026)

    assertEquals(2, overview.totalTransactions)
    assertEquals(210000L, overview.totalNominal)
    assertEquals(105000L, overview.averagePerTransaction)
    assertEquals(1, overview.thisMonthTransactions)
    assertEquals(154000L, overview.thisMonthNominal)
    assertEquals(4, overview.totalBillRecipients)
    assertEquals(3, overview.totalSentRecipients)
    assertEquals(1, overview.pendingRecipients)
    assertEquals(0.75f, overview.sentProgressFraction, 0.001f)
  }

  @Test
  fun overviewCalculator_handlesEmptyHistory() {
    val overview = TransactionOverviewCalculator.calculate(emptyList())
    assertEquals(0, overview.totalTransactions)
    assertEquals(0L, overview.totalNominal)
    assertEquals(0f, overview.sentProgressFraction, 0.001f)
  }
}
