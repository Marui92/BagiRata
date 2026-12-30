package com.bagirata.app.model

import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

data class BillItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val quantity: Int = 1,
  val totalPrice: Long,
  val assignedPersonIds: Set<String> = emptySet(),
  val autoMappedFromAudio: Boolean = false,
)

data class Person(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val phoneNumber: String = "",
  val isSent: Boolean = false,
  val sentAtEpochMs: Long? = null,
  val isPaid: Boolean = false,
  val paidAtEpochMs: Long? = null,
) {
  val hasWhatsAppNumber: Boolean
    get() = Formatters.normalizeWhatsAppNumber(phoneNumber).isNotBlank()
}

enum class WhatsAppNarrativeMode(val label: String, val emoji: String) {
  RANDOM("Acak", "🎲"),
  HEALTH("Kesehatan", "💚"),
  CALORIES("Est. Kalori", "🔥"),
  FUN("Fun", "😄"),
  OFF("Matikan", "🚫"),
}

data class PersonNarrative(
  val styleLabel: String,
  val text: String,
  val usedAi: Boolean,
)

data class BillExtras(
  val taxAmount: Long = 0L,
  val serviceAmount: Long = 0L,
  val discountAmount: Long = 0L,
)

data class AssignedItemShare(
  val item: BillItem,
  val shareAmount: Long,
  val splitCount: Int,
)

data class PersonBillSummary(
  val person: Person,
  val items: List<AssignedItemShare>,
  val subtotal: Long,
  val taxShare: Long,
  val serviceShare: Long,
  val discountShare: Long,
  val grandTotal: Long,
)

object Formatters {
  private val idLocale = Locale.forLanguageTag("id-ID")

  fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(idLocale)
    return if (amount < 0) {
      "-Rp ${formatter.format(-amount)}"
    } else {
      "Rp ${formatter.format(amount)}"
    }
  }

  /**
   * Normalizes an Indonesian or international phone number into digits-only format
   * suitable for WhatsApp `https://wa.me/<number>` links (e.g. `0812-3456-7890` -> `6281234567890`).
   */
  fun normalizeWhatsAppNumber(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    if (digits.isEmpty()) return ""
    return when {
      digits.startsWith("0") -> "62${digits.drop(1)}"
      digits.startsWith("8") -> "62$digits"
      else -> digits
    }
  }

  fun formatDisplayPhone(raw: String): String {
    val normalized = normalizeWhatsAppNumber(raw)
    return if (normalized.isNotEmpty()) "+$normalized" else raw
  }
}
