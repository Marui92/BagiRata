package com.bagirata.app

import com.bagirata.app.domain.BillCalculator
import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.BillItem
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.Person
import com.bagirata.app.ocr.ReceiptParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BagiRataUnitTest {

  @Test
  fun normalizeWhatsAppNumber_handlesIndonesianFormats() {
    assertEquals("6281234567890", Formatters.normalizeWhatsAppNumber("0812-3456-7890"))
    assertEquals("6281234567890", Formatters.normalizeWhatsAppNumber("+62 812 3456 7890"))
    assertEquals("6281234567890", Formatters.normalizeWhatsAppNumber("81234567890"))
  }

  @Test
  fun receiptParser_extractsItemsAndExtrasAndIgnoresTotals() {
    val lines =
      listOf(
        "WARUNG KOPI NUSANTARA",
        "Jl. Sudirman No. 10",
        "2x Nasi Goreng Spesial 70.000",
        "Es Teh Manis Rp 10.000",
        "Subtotal 80.000",
        "PB1 10% 8.000",
        "Service 4.000",
        "Diskon 2.000",
        "Total 90.000",
        "QRIS 90.000",
      )

    val parsed = ReceiptParser.parse(lines)

    assertEquals(2, parsed.items.size)
    assertEquals("Nasi Goreng Spesial", parsed.items[0].name)
    assertEquals(2, parsed.items[0].quantity)
    assertEquals(70000L, parsed.items[0].totalPrice)

    assertEquals("Es Teh Manis", parsed.items[1].name)
    assertEquals(1, parsed.items[1].quantity)
    assertEquals(10000L, parsed.items[1].totalPrice)

    assertEquals(8000L, parsed.extras.taxAmount)
    assertEquals(4000L, parsed.extras.serviceAmount)
    assertEquals(2000L, parsed.extras.discountAmount)
  }

  @Test
  fun receiptParser_handlesTwoLineMokaPosAndOcrNoise() {
    val lines =
      listOf(
        "Jakarta - Veteran",
        "Jalan RC Veteran No 6, Pesanggrahan",
        "087836375058",
        "30 Des 2026 13:05",
        "Receipt Number EWHNHQ",
        "Order ID 3WE0043",
        "Collected By Sate Pak Manto",
        "*Dine in*",
        "Sate Kambing",
        "1x 870.000 70.800",
        "Nasi Goreng Kambing",
        "1x @48.000 48.000",
        "Nasi Goreng Polos",
        "3x 820. 000 60.008",
        "Thengkleng Rica",
        "4x 70.000 280.000",
        "Thengkleng Seger",
        "1x Q70.000 70.000",
        "Nasi Putih",
        "4x 88. D80 32.000",
        "Es Teh Manis",
        "2x @7.000 14.000",
        "Es Jeruk Manis",
        "5x 012.000 62.000",
        "Jeruk Hangat Manis",
        "1x @12.000 12.000",
        "Air Mineral",
        "2x @7.000 14.000",
        "Kerupuk Terung",
        "5x Q3.000 16.800",
        "----------------------",
        "Subtota1 Rp 675.000",
        "Tax(10%)",
        "Rp 67.500",
        "T0tal Rp 742.500",
        "0ther Rp 742.500",
        "QRIS Bank MANDIRI",
      )

    val parsed = ReceiptParser.parse(lines)

    assertEquals("Sate Pak Manto", parsed.detectedMerchant)
    assertEquals(11, parsed.items.size)
    assertEquals("Sate Kambing", parsed.items[0].name)
    assertEquals(1, parsed.items[0].quantity)
    assertEquals(70000L, parsed.items[0].totalPrice)

    assertEquals("Nasi Goreng Polos", parsed.items[2].name)
    assertEquals(3, parsed.items[2].quantity)
    assertEquals(60000L, parsed.items[2].totalPrice)

    assertEquals("Thengkleng Rica", parsed.items[3].name)
    assertEquals(4, parsed.items[3].quantity)
    assertEquals(280000L, parsed.items[3].totalPrice)

    assertEquals("Kerupuk Terung", parsed.items[10].name)
    assertEquals(5, parsed.items[10].quantity)
    assertEquals(15000L, parsed.items[10].totalPrice)

    assertEquals(675000L, parsed.items.sumOf { it.totalPrice })
    assertEquals(67500L, parsed.extras.taxAmount)
  }

  @Test
  fun billCalculator_splitsSharedItemsAndProportionalExtras() {
    val budi = Person(id = "p1", name = "Budi", phoneNumber = "0811111111")
    val ani = Person(id = "p2", name = "Ani", phoneNumber = "0822222222")

    val items =
      listOf(
        BillItem(id = "i1", name = "Nasi Goreng", quantity = 1, totalPrice = 40000L, assignedPersonIds = setOf("p1")),
        BillItem(id = "i2", name = "Pizza Sharing", quantity = 1, totalPrice = 60000L, assignedPersonIds = setOf("p1", "p2")),
      )
    val extras = BillExtras(taxAmount = 10000L, serviceAmount = 0L, discountAmount = 0L)

    val summaries = BillCalculator.calculatePersonSummaries(items, listOf(budi, ani), extras)
    val budiSummary = summaries.first { it.person.id == "p1" }
    val aniSummary = summaries.first { it.person.id == "p2" }

    // Budi: 40.000 + 30.000 (half pizza) = 70.000 subtotal + 7.000 tax = 77.000
    assertEquals(70000L, budiSummary.subtotal)
    assertEquals(7000L, budiSummary.taxShare)
    assertEquals(77000L, budiSummary.grandTotal)

    // Ani: 30.000 (half pizza) = 30.000 subtotal + 3.000 tax = 33.000
    assertEquals(30000L, aniSummary.subtotal)
    assertEquals(3000L, aniSummary.taxShare)
    assertEquals(33000L, aniSummary.grandTotal)

    val msg = BillCalculator.buildWhatsAppMessage(budiSummary, "Makan Siang")
    assertTrue(msg.contains("Budi"))
    assertTrue(msg.contains("Pizza Sharing (patungan 1/2)"))
    assertTrue(msg.contains("77.000"))
  }
}
