package com.bagirata.app

import com.bagirata.app.audio.OfflineTranscriptOrderParser
import com.bagirata.app.domain.BillCalculator
import com.bagirata.app.domain.ItemAllocation
import com.bagirata.app.domain.OrderBookMatcher
import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.BillItem
import com.bagirata.app.model.BookedOrderItem
import com.bagirata.app.model.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderBookUnitTest {

  @Test
  fun offlineTranscriptParser_extractsPeopleQuantitiesAndSharedDishes() {
    val transcript =
      "Budi pesan nasi goreng 1 sama es teh dua, Ani pesan ayam bakar, pizza margherita sharing buat Budi dan Ani"
    val parsed = OfflineTranscriptOrderParser.parse(transcript, knownPersonNames = listOf("Budi Santoso", "Ani"))

    assertEquals(4, parsed.orders.size)

    val nasgor = parsed.orders[0]
    assertEquals("Nasi Goreng", nasgor.itemName)
    assertEquals(1, nasgor.quantity)
    assertEquals(listOf("Budi Santoso"), nasgor.personNames)

    val esTeh = parsed.orders[1]
    assertEquals("Es Teh", esTeh.itemName)
    assertEquals(2, esTeh.quantity)
    assertEquals(listOf("Budi Santoso"), esTeh.personNames)

    val ayam = parsed.orders[2]
    assertEquals("Ayam Bakar", ayam.itemName)
    assertEquals(1, ayam.quantity)
    assertEquals(listOf("Ani"), ayam.personNames)

    val pizza = parsed.orders[3]
    assertEquals("Pizza Margherita", pizza.itemName)
    assertTrue(pizza.isShared)
    assertEquals(setOf("Budi Santoso", "Ani"), pizza.personNames.toSet())
  }

  @Test
  fun orderBookMatcher_splitsUnequalQuantitiesAndPreservesExactTotal() {
    val budi = Person(id = "p1", name = "Budi", phoneNumber = "0811111111")
    val ani = Person(id = "p2", name = "Ani", phoneNumber = "0822222222")

    val billItems =
      listOf(
        BillItem(id = "b1", name = "ICED TEA SWT", quantity = 3, totalPrice = 30000L),
      )

    val booked =
      listOf(
        BookedOrderItem(name = "Es Teh Manis", quantity = 2, personIds = setOf("p1")),
        BookedOrderItem(name = "Es Teh Manis", quantity = 1, personIds = setOf("p2")),
      )

    val result = OrderBookMatcher.matchOffline(billItems, booked, listOf(budi, ani))

    assertEquals(1, result.splitItemCount)
    assertEquals(2, result.resolvedItems.size)
    assertEquals(30000L, result.resolvedItems.sumOf { it.totalPrice })

    val budiSlice = result.resolvedItems.first { "p1" in it.assignedPersonIds }
    val aniSlice = result.resolvedItems.first { "p2" in it.assignedPersonIds }

    assertEquals(2, budiSlice.quantity)
    assertEquals(20000L, budiSlice.totalPrice)
    assertTrue(budiSlice.autoMappedFromAudio)

    assertEquals(1, aniSlice.quantity)
    assertEquals(10000L, aniSlice.totalPrice)
    assertTrue(aniSlice.autoMappedFromAudio)
  }

  @Test
  fun orderBookMatcher_leavesUnassignedRemainderWhenBookedQtyLessThanReceiptQty() {
    val budi = Person(id = "p1", name = "Budi", phoneNumber = "0811111111")
    val ani = Person(id = "p2", name = "Ani", phoneNumber = "0822222222")

    val billItems =
      listOf(
        BillItem(id = "b1", name = "Es Teh Manis", quantity = 3, totalPrice = 30000L),
      )

    val allocations =
      mapOf(
        0 to
          listOf(
            ItemAllocation(personIds = setOf("p1"), quantity = 1, isShared = false),
            ItemAllocation(personIds = setOf("p2"), quantity = 1, isShared = false),
          )
      )

    val result = OrderBookMatcher.applyAllocationsToBillItems(billItems, allocations, usedAi = true)

    assertEquals(3, result.resolvedItems.size)
    assertEquals(2, result.matchedItemCount)
    assertEquals(1, result.unmatchedItemCount)
    assertEquals(30000L, result.resolvedItems.sumOf { it.totalPrice })

    val unassigned = result.resolvedItems.single { it.assignedPersonIds.isEmpty() }
    assertEquals(1, unassigned.quantity)
    assertEquals(10000L, unassigned.totalPrice)
    assertFalse(unassigned.autoMappedFromAudio)
  }

  @Test
  fun orderBookMatcher_matchesPosAbbreviationsAndComputesExactPersonBills() {
    val budi = Person(id = "p1", name = "Budi", phoneNumber = "0811111111")
    val ani = Person(id = "p2", name = "Ani", phoneNumber = "0822222222")
    val reza = Person(id = "p3", name = "Reza", phoneNumber = "") // temporary audio person without WA

    val billItems =
      listOf(
        BillItem(name = "NSI GRG SPCL", quantity = 2, totalPrice = 70000L),
        BillItem(name = "AYM BKR MDU", quantity = 1, totalPrice = 45000L),
        BillItem(name = "Pizza Margherita (Sharing)", quantity = 1, totalPrice = 96000L),
        BillItem(name = "Es Teh Manis", quantity = 3, totalPrice = 30000L),
        BillItem(name = "Kopi Susu Gula Aren", quantity = 1, totalPrice = 28000L),
      )

    val booked =
      listOf(
        BookedOrderItem(name = "Nasgor", quantity = 1, personIds = setOf("p1")),
        BookedOrderItem(name = "Nasgor", quantity = 1, personIds = setOf("p3")),
        BookedOrderItem(name = "Ayam Bakar", quantity = 1, personIds = setOf("p2")),
        BookedOrderItem(name = "Pizza Margherita", quantity = 1, personIds = setOf("p1", "p2", "p3"), isShared = true),
        BookedOrderItem(name = "Es Teh", quantity = 2, personIds = setOf("p1")),
        BookedOrderItem(name = "Es Teh", quantity = 1, personIds = setOf("p2")),
        BookedOrderItem(name = "Kopsus Gula Aren", quantity = 1, personIds = setOf("p3")),
      )

    val matched = OrderBookMatcher.matchOffline(billItems, booked, listOf(budi, ani, reza))
    assertEquals(0, matched.unmatchedItemCount)
    assertEquals(269000L, matched.resolvedItems.sumOf { it.totalPrice })

    val summaries = BillCalculator.calculatePersonSummaries(matched.resolvedItems, listOf(budi, ani, reza), BillExtras())
    val budiTotal = summaries.first { it.person.id == "p1" }.grandTotal
    val aniTotal = summaries.first { it.person.id == "p2" }.grandTotal
    val rezaTotal = summaries.first { it.person.id == "p3" }.grandTotal

    // Budi: 35k (nasgor) + 32k (1/3 pizza) + 20k (2x es teh) = 87k
    assertEquals(87000L, budiTotal)
    // Ani: 45k (ayam bakar) + 32k (1/3 pizza) + 10k (1x es teh) = 87k
    assertEquals(87000L, aniTotal)
    // Reza: 35k (nasgor) + 32k (1/3 pizza) + 28k (kopsus) = 95k
    assertEquals(95000L, rezaTotal)
    assertFalse(reza.hasWhatsAppNumber)
  }
}
