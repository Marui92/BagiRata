package com.bagirata.app

import com.bagirata.app.domain.BillCalculator
import com.bagirata.app.domain.TripSettlementCalculator
import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.BillItem
import com.bagirata.app.model.PaymentAccount
import com.bagirata.app.model.PaymentProfile
import com.bagirata.app.model.Person
import com.bagirata.app.model.TransactionOverviewCalculator
import com.bagirata.app.model.TransactionRecord
import com.bagirata.app.model.TripExpense
import com.bagirata.app.ui.BagiRataViewModel
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BagiRataV2UnitTest {

  @Test
  fun tripSettlementCalculator_minimizesTransfersAcrossMultiplePayers() {
    val budi = Person(id = "p1", name = "Budi", phoneNumber = "08111")
    val ani = Person(id = "p2", name = "Ani", phoneNumber = "08222")
    val reza = Person(id = "p3", name = "Reza", phoneNumber = "08333")
    val all = setOf("p1", "p2", "p3")

    val expenses =
      listOf(
        TripExpense(title = "Makan Siang", amount = 300000L, paidByPersonId = "p1", splitAmongPersonIds = all),
        TripExpense(title = "Kopi & Snack", amount = 90000L, paidByPersonId = "p2", splitAmongPersonIds = all),
        TripExpense(title = "Tol & Parkir", amount = 60000L, paidByPersonId = "p3", splitAmongPersonIds = all),
      )

    val summary = TripSettlementCalculator.calculate(expenses, listOf(budi, ani, reza))

    assertEquals(450000L, summary.totalExpenses)
    // Each share is 150k -> Budi +150k, Ani -60k, Reza -90k -> 2 minimal transfers
    assertEquals(2, summary.transfers.size)
    assertEquals("Reza", summary.transfers[0].fromPerson.name)
    assertEquals("Budi", summary.transfers[0].toPerson.name)
    assertEquals(90000L, summary.transfers[0].amount)

    assertEquals("Ani", summary.transfers[1].fromPerson.name)
    assertEquals("Budi", summary.transfers[1].toPerson.name)
    assertEquals(60000L, summary.transfers[1].amount)

    val msg = TripSettlementCalculator.buildTripSummaryMessage("Roadtrip", expenses, summary)
    assertTrue(msg.contains("Roadtrip"))
    assertTrue(msg.contains("90.000"))
    assertTrue(msg.contains("60.000"))
  }

  @Test
  fun billCalculator_appendsActivePaymentAccountsAndBuildsPoliteReminder() {
    val budi = Person(id = "p1", name = "Budi", phoneNumber = "08111", isSent = true, isPaid = false)
    val items = listOf(BillItem(name = "Nasi Goreng", quantity = 1, totalPrice = 50000L, assignedPersonIds = setOf("p1")))
    val summary = BillCalculator.calculatePersonSummaries(items, listOf(budi), BillExtras()).single()

    val paymentProfile =
      PaymentProfile(
        accounts =
          listOf(
            PaymentAccount(provider = "BCA", accountNumber = "1234567890", accountHolder = "Rizky", isEnabled = true),
            PaymentAccount(provider = "OVO", accountNumber = "089999999", accountHolder = "Rizky", isEnabled = false),
          ),
        includeInWhatsApp = true,
      )

    val msg = BillCalculator.buildWhatsAppMessage(summary, "Warung Kopi", paymentProfile = paymentProfile)
    assertTrue(msg.contains("Transfer ke:"))
    assertTrue(msg.contains("BCA: 1234567890 (a.n. Rizky)"))
    assertFalse(msg.contains("OVO"))

    val reminder = BillCalculator.buildPaymentReminderMessage(summary, "Warung Kopi", paymentProfile = paymentProfile)
    assertTrue(reminder.contains("mengingatkan"))
    assertTrue(reminder.contains("Rp 50.000"))
    assertTrue(reminder.contains("BCA: 1234567890"))
  }

  @Test
  fun overviewCalculator_computesUnpaidReceivablesTopInsightsAndSixMonthTrend() {
    val dec2026 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 31, 12, 0, 0) }.timeInMillis

    val rec1 =
      TransactionRecord(
        id = "tx1",
        billTitle = "Sate Pak Manto",
        createdAtEpochMs = dec2026,
        items = listOf(BillItem(name = "Sate", quantity = 2, totalPrice = 100000L, assignedPersonIds = setOf("p1", "p2"))),
        people =
          listOf(
            Person(id = "p1", name = "Budi", phoneNumber = "08111", isSent = true, isPaid = true),
            Person(id = "p2", name = "Ani", phoneNumber = "08222", isSent = true, isPaid = false),
          ),
      )

    val rec2 =
      TransactionRecord(
        id = "tx2",
        billTitle = "Sate Pak Manto",
        createdAtEpochMs = dec2026,
        items = listOf(BillItem(name = "Sate", quantity = 1, totalPrice = 60000L, assignedPersonIds = setOf("p1"))),
        people = listOf(Person(id = "p1", name = "Budi", phoneNumber = "08111", isSent = true, isPaid = true)),
      )

    val overview = TransactionOverviewCalculator.calculate(listOf(rec1, rec2), nowEpochMs = dec2026)

    assertEquals(160000L, overview.totalNominal)
    assertEquals(50000L, overview.totalUnpaidNominal)
    assertEquals(110000L, overview.totalPaidNominal)
    assertEquals(2, overview.totalPaidRecipients)
    assertEquals(1, overview.unpaidRecipients)
    assertEquals("Sate Pak Manto", overview.topMerchant)
    assertEquals("Budi", overview.topFriend)
    assertEquals(6, overview.monthlyTrend.size)
    assertEquals(160000L, overview.monthlyTrend.last().totalAmount)
  }

  @Test
  fun viewModel_togglePersonPaidUpdatesFlagAndTimestamp() {
    val vm = BagiRataViewModel()
    vm.addPerson("Budi", "081234567890")
    val id = vm.uiState.value.people.single().id

    assertFalse(vm.uiState.value.people.single().isPaid)
    vm.togglePersonPaid(id)
    assertTrue(vm.uiState.value.people.single().isPaid)
    assertNotNull(vm.uiState.value.people.single().paidAtEpochMs)
    assertEquals(1, vm.uiState.value.paidCount)

    vm.togglePersonPaid(id)
    assertFalse(vm.uiState.value.people.single().isPaid)
    assertEquals(0, vm.uiState.value.paidCount)
  }
}
