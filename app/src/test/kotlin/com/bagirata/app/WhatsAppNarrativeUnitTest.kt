package com.bagirata.app

import com.bagirata.app.domain.BillCalculator
import com.bagirata.app.domain.WhatsAppNarrativeGenerator
import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.BillItem
import com.bagirata.app.model.Person
import com.bagirata.app.model.WhatsAppNarrativeMode
import com.bagirata.app.ui.BagiRataViewModel
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppNarrativeUnitTest {

  private fun sampleSummaries() =
    BillCalculator.calculatePersonSummaries(
      items =
        listOf(
          BillItem(id = "i1", name = "Nasi Goreng Spesial", quantity = 1, totalPrice = 35000L, assignedPersonIds = setOf("p1")),
          BillItem(id = "i2", name = "Es Teh Manis", quantity = 2, totalPrice = 20000L, assignedPersonIds = setOf("p1")),
          BillItem(id = "i3", name = "Pizza Margherita (Sharing)", quantity = 1, totalPrice = 96000L, assignedPersonIds = setOf("p1", "p2", "p3")),
          BillItem(id = "i4", name = "Thengkleng Rica", quantity = 1, totalPrice = 70000L, assignedPersonIds = setOf("p2")),
          BillItem(id = "i5", name = "Air Mineral", quantity = 1, totalPrice = 7000L, assignedPersonIds = setOf("p3")),
        ),
      people =
        listOf(
          Person(id = "p1", name = "Budi", phoneNumber = "0811111111"),
          Person(id = "p2", name = "Ani", phoneNumber = "0822222222"),
          Person(id = "p3", name = "Reza", phoneNumber = "0833333333"),
        ),
      extras = BillExtras(taxAmount = 22800L),
    )

  @Test
  fun buildWhatsAppMessage_includesNarrativeSectionWhenProvided() {
    val budiSummary = sampleSummaries().first { it.person.id == "p1" }
    val msg =
      BillCalculator.buildWhatsAppMessage(
        summary = budiSummary,
        billTitle = "Makan Bareng",
        narrative = "Jangan lupa minum air putih ekstra ya!",
      )

    assertTrue(msg.contains("Catatan Buat Budi"))
    assertTrue(msg.contains("Jangan lupa minum air putih ekstra ya!"))
    assertTrue(msg.endsWith("Dikirim via BagiRata"))

    val plainMsg = BillCalculator.buildWhatsAppMessage(summary = budiSummary, billTitle = "Makan Bareng")
    assertFalse(plainMsg.contains("Catatan Buat Budi"))
  }

  @Test
  fun narrativeGenerator_randomModeDistributesStylesAndProducesNotesForEveryone() = runTest {
    val summaries = sampleSummaries()
    val notes =
      WhatsAppNarrativeGenerator.generateNarratives(
        summaries = summaries,
        billTitle = "Warung Kopi",
        mode = WhatsAppNarrativeMode.RANDOM,
        apiKey = "",
        random = Random(42),
      )

    assertEquals(3, notes.size)
    // With 3 people and 3 concrete modes (HEALTH, CALORIES, FUN), RANDOM shuffles to give each person a distinct style!
    assertEquals(3, notes.values.map { it.styleLabel }.toSet().size)
    assertTrue(notes.values.all { it.text.isNotBlank() && !it.usedAi })
  }

  @Test
  fun narrativeGenerator_offModeReturnsEmptyAndCaloriesEstimatesReasonably() = runTest {
    val summaries = sampleSummaries()
    val offNotes =
      WhatsAppNarrativeGenerator.generateNarratives(
        summaries = summaries,
        billTitle = "Warung Kopi",
        mode = WhatsAppNarrativeMode.OFF,
        apiKey = "",
      )
    assertTrue(offNotes.isEmpty())

    val calNotes =
      WhatsAppNarrativeGenerator.generateNarratives(
        summaries = summaries,
        billTitle = "Warung Kopi",
        mode = WhatsAppNarrativeMode.CALORIES,
        apiKey = "",
      )
    assertTrue(calNotes.getValue("p1").text.contains("kkal"))
    assertTrue(WhatsAppNarrativeGenerator.estimateCalories(summaries.first { it.person.id == "p1" }) > 500)
  }

  @Test
  fun viewModel_markPersonSentSetsFlagAndTimestampAndDefaultModeIsRandom() {
    val vm = BagiRataViewModel()
    assertEquals(WhatsAppNarrativeMode.RANDOM, vm.uiState.value.narrativeMode)

    vm.addPerson("Budi", "081234567890")
    val budiId = vm.uiState.value.people.single().id
    assertFalse(vm.uiState.value.people.single().isSent)
    assertEquals(0, vm.uiState.value.sentCount)

    vm.markPersonSent(budiId, sent = true)
    val updated = vm.uiState.value.people.single()
    assertTrue(updated.isSent)
    assertNotNull(updated.sentAtEpochMs)
    assertEquals(1, vm.uiState.value.sentCount)
  }
}
