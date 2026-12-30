package com.bagirata.app.domain

import com.bagirata.app.model.AssignedItemShare
import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.BillItem
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.PaymentProfile
import com.bagirata.app.model.Person
import com.bagirata.app.model.PersonBillSummary
import kotlin.math.roundToLong

object BillCalculator {

  fun calculatePersonSummaries(
    items: List<BillItem>,
    people: List<Person>,
    extras: BillExtras,
  ): List<PersonBillSummary> {
    if (people.isEmpty()) return emptyList()

    val assignedSubtotalTotal =
      items.sumOf { item ->
        if (item.assignedPersonIds.any { id -> people.any { it.id == id } }) item.totalPrice else 0L
      }

    return people.map { person ->
      val personShares = mutableListOf<AssignedItemShare>()
      var personSubtotal = 0L

      for (item in items) {
        val validAssignees = item.assignedPersonIds.filter { id -> people.any { it.id == id } }
        if (person.id in validAssignees) {
          val splitCount = validAssignees.size
          val share = (item.totalPrice.toDouble() / splitCount).roundToLong()
          personShares.add(AssignedItemShare(item = item, shareAmount = share, splitCount = splitCount))
          personSubtotal += share
        }
      }

      val ratio =
        if (assignedSubtotalTotal > 0L) {
          personSubtotal.toDouble() / assignedSubtotalTotal.toDouble()
        } else {
          0.0
        }

      val taxShare = (extras.taxAmount * ratio).roundToLong()
      val serviceShare = (extras.serviceAmount * ratio).roundToLong()
      val discountShare = (extras.discountAmount * ratio).roundToLong()
      val grandTotal = (personSubtotal + taxShare + serviceShare - discountShare).coerceAtLeast(0L)

      PersonBillSummary(
        person = person,
        items = personShares,
        subtotal = personSubtotal,
        taxShare = taxShare,
        serviceShare = serviceShare,
        discountShare = discountShare,
        grandTotal = grandTotal,
      )
    }
  }

  fun buildWhatsAppMessage(
    summary: PersonBillSummary,
    billTitle: String,
    narrative: String? = null,
    paymentProfile: PaymentProfile? = null,
  ): String {
    val sb = StringBuilder()
    val title = billTitle.ifBlank { "Split Bill BagiRata" }
    sb.appendLine("Halo ${summary.person.name}! Ini rincian patungan *$title*:")
    sb.appendLine()

    if (summary.items.isEmpty()) {
      sb.appendLine("(Belum ada item yang di-assign)")
    } else {
      for (share in summary.items) {
        val patunganNote = if (share.splitCount > 1) " (patungan 1/${share.splitCount})" else ""
        sb.appendLine("• ${share.item.name}$patunganNote: ${Formatters.formatRupiah(share.shareAmount)}")
      }
    }

    sb.appendLine()
    sb.appendLine("Subtotal: ${Formatters.formatRupiah(summary.subtotal)}")
    if (summary.taxShare > 0L) {
      sb.appendLine("Pajak/PB1: ${Formatters.formatRupiah(summary.taxShare)}")
    }
    if (summary.serviceShare > 0L) {
      sb.appendLine("Service: ${Formatters.formatRupiah(summary.serviceShare)}")
    }
    if (summary.discountShare > 0L) {
      sb.appendLine("Diskon: -${Formatters.formatRupiah(summary.discountShare)}")
    }
    sb.appendLine("*Total Tagihan: ${Formatters.formatRupiah(summary.grandTotal)}*")

    appendPaymentBlock(sb, paymentProfile)

    val cleanNarrative = narrative?.trim().orEmpty()
    if (cleanNarrative.isNotBlank()) {
      sb.appendLine()
      sb.appendLine("💡 *Catatan Buat ${summary.person.name}:*")
      sb.appendLine(cleanNarrative)
    }
    sb.appendLine()
    sb.append("Dikirim via BagiRata")
    return sb.toString()
  }

  fun buildPaymentReminderMessage(
    summary: PersonBillSummary,
    billTitle: String,
    paymentProfile: PaymentProfile? = null,
  ): String {
    val title = billTitle.ifBlank { "Split Bill BagiRata" }
    val sb = StringBuilder()
    sb.appendLine("Halo ${summary.person.name} 👋")
    sb.appendLine("Sekadar mengingatkan dengan sopan untuk patungan *$title* sebesar *${Formatters.formatRupiah(summary.grandTotal)}* ya 🙏")
    appendPaymentBlock(sb, paymentProfile)
    sb.appendLine()
    sb.appendLine("Kalau sudah transfer boleh kabari ya. Terima kasih banyak! 😊")
    sb.append("Dikirim via BagiRata")
    return sb.toString()
  }

  fun buildGroupSummaryMessage(
    summaries: List<PersonBillSummary>,
    billTitle: String,
    paymentProfile: PaymentProfile? = null,
  ): String {
    val title = billTitle.ifBlank { "Split Bill BagiRata" }
    val sb = StringBuilder()
    sb.appendLine("*Ringkasan $title*")
    sb.appendLine()
    var grandAll = 0L
    for (s in summaries) {
      grandAll += s.grandTotal
      val paidBadge = if (s.person.isPaid) " ✅" else ""
      sb.appendLine("• *${s.person.name}*: ${Formatters.formatRupiah(s.grandTotal)}$paidBadge")
    }
    sb.appendLine()
    sb.appendLine("Total Keseluruhan: *${Formatters.formatRupiah(grandAll)}*")
    appendPaymentBlock(sb, paymentProfile)
    return sb.toString().trimEnd()
  }

  private fun appendPaymentBlock(sb: StringBuilder, paymentProfile: PaymentProfile?) {
    if (paymentProfile == null || !paymentProfile.includeInWhatsApp) return
    val active = paymentProfile.activeAccounts
    if (active.isEmpty()) return
    sb.appendLine()
    sb.appendLine("💳 *Transfer ke:*")
    for (acc in active) {
      val holder = acc.accountHolder.trim().takeIf { it.isNotBlank() }?.let { " (a.n. $it)" }.orEmpty()
      sb.appendLine("• ${acc.provider}: ${acc.accountNumber}$holder")
    }
  }
}
