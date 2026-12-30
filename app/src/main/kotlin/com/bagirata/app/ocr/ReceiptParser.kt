package com.bagirata.app.ocr

import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.BillItem
import kotlin.math.abs
import kotlin.math.roundToLong

data class ParsedReceipt(
  val items: List<BillItem>,
  val extras: BillExtras,
  val rawLines: List<String>,
  val detectedMerchant: String? = null,
)

/**
 * Parses OCR text lines from Indonesian restaurant/cafe receipts into structured items and extras.
 * Supports both single-line ("2x Nasi Goreng 70.000") and two-line POS formats (Moka/Pawoon/Majoo):
 *   Line 1: "Sate Kambing"
 *   Line 2: "1x  @70.000   70.000"
 */
object ReceiptParser {

  private val ignoreKeywords =
    listOf(
      "subtotal",
      "sub total",
      "sub-total",
      "total",
      "grand total",
      "tunai",
      "cash",
      "kembali",
      "kembalian",
      "change",
      "qris",
      "debit",
      "credit",
      "bca",
      "mandiri",
      "bni",
      "bri",
      "gopay",
      "ovo",
      "dana",
      "shopeepay",
      "other",
      "terima kasih",
      "thank you",
      "kasir",
      "cashier",
      "meja",
      "table",
      "receipt number",
      "order id",
      "collected by",
      "dine in",
      "take away",
      "takeaway",
      "delivery",
      "struk",
      "receipt",
      "npwp",
      "telp",
      "jl.",
      "jalan ",
      "pesanggrahan",
      "jakarta",
      "dki",
      "ig:",
      "wifi",
      "password",
    )

  private val taxKeywords = listOf("tax", "pb1", "pb 1", "ppn", "pajak", "vat", "rest. tax")
  private val serviceKeywords = listOf("service", "svc", "layanan", "biaya layanan")
  private val discountKeywords = listOf("diskon", "discount", "disc", "promo", "voucher", "potongan")

  // Matches trailing price like "70.000", "70, 000", "70, Ø00", "Rp 67.500", "60.008", "12.D00"
  private val trailingPriceRegex =
    Regex(
      """(?:rp\.?\s*)?(-?[\dØOoD]{1,3}(?:\s*[.,]\s*[\dØOoBD]{3})+|-?\d{4,})(?:\s*[.,]-)?\s*$""",
      RegexOption.IGNORE_CASE,
    )

  private val percentRegex = Regex("""(\d{1,2})\s*%""")

  // Matches qty + @unitPrice line like "1x @70.000", "3x @20.000", "4x e70.000", "1x Q70.000", "4x 88. D80"
  private val qtyAndUnitPriceRegex =
    Regex(
      """^(\d{1,2})\s*[xX*]\s*(?:[@8eEQqCG]?\s*([\dØOoBD.,\s]+))?$""",
      RegexOption.IGNORE_CASE,
    )

  // Matches leading qty like "2x Nasi Goreng" or "2 Nasi Goreng"
  private val leadingQtyRegex = Regex("""^(\d{1,2})\s*[xX*]?\s+(.+)$""")

  // Matches inline qty like "Nasi Goreng x2" or "Nasi Goreng 2x"
  private val inlineQtyRegex = Regex("""^(.+?)\s+(?:x\s*(\d{1,2})|(\d{1,2})\s*x)$""", RegexOption.IGNORE_CASE)

  // Strips stray qty + @unitPrice artifacts if two lines got merged, e.g. "Nasi Goreng Kambing 1x 848. 000"
  private val embeddedQtyUnitRegex =
    Regex("""\b\d{1,2}\s*[xX*]\s*[@8]?\s*[\dØOoB.,\s]{3,}$""")
  private val leadingUnitPriceRegex =
    Regex("""^[@]?\s*[\dØOoB]{1,3}\s*[.,]\s*[\dØOoB]{3}\s+(.+)$""")
  // Matches separator lines like "----------------" or "========"
  private val separatorRegex = Regex("""^[-=_*.\s]{3,}$""")

  // Matches noisy OCR variants of Subtotal/Total/Payment lines
  private val footerTotalRegex =
    Regex("""\b(?:sub\s*[-]?\s*t[o0]t[a4][l1i]|grand\s*t[o0]t[a4][l1i]|t[o0]t[a4][l1i]|pembulatan|rounding|tagihan|amount\s*due|0ther|other|qris|tunai|kembalian)\b""", RegexOption.IGNORE_CASE)

  // Matches phone numbers, dates, timestamps, postal codes
  private val metadataLineRegex =
    Regex("""^(?:\+?\d[\d\s-]{7,}|.*\b\d{1,2}:\d{2}\b.*|.*\b20\d{2}\b.*)$""")

  fun parse(lines: List<String>): ParsedReceipt {
    val items = mutableListOf<BillItem>()
    var taxAmount = 0L
    var serviceAmount = 0L
    var discountAmount = 0L
    var taxPercentHint: Int? = null
    var pendingItemName: String? = null
    var pendingExtraType: String? = null
    var inFooterSection = false
    var detectedMerchant: String? = null

    for (rawLine in lines) {
      val line = rawLine.trim()
      if (line.length < 2) continue
      if (separatorRegex.matches(line)) {
        pendingItemName = null
        continue
      }

      val lower = line.lowercase()

      // Capture merchant name if "Collected By <Merchant>" appears
      if (lower.startsWith("collected by")) {
        val merchant = line.drop("collected by".length).trim(' ', ':', '-')
        if (merchant.isNotBlank()) detectedMerchant = merchant
        pendingItemName = null
        continue
      }

      if (metadataLineRegex.matches(line)) {
        pendingItemName = null
        continue
      }

      val priceMatch = trailingPriceRegex.find(line)
      if (priceMatch == null) {
        when {
          taxKeywords.any { lower.contains(it) } -> {
            pendingExtraType = "TAX"
            percentRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()?.let { pct ->
              if (pct in 1..30) taxPercentHint = pct
            }
            pendingItemName = null
            continue
          }
          serviceKeywords.any { lower.contains(it) } -> {
            pendingExtraType = "SERVICE"
            pendingItemName = null
            continue
          }
          discountKeywords.any { lower.contains(it) } -> {
            pendingExtraType = "DISCOUNT"
            pendingItemName = null
            continue
          }
        }
        pendingExtraType = null
        // Line has no trailing price: could be header metadata or a two-line item name
        val isMetadata =
          ignoreKeywords.any { lower.contains(it) } ||
            metadataLineRegex.matches(line) ||
            line.none { it.isLetter() } ||
            line.count { it.isDigit() } > line.count { it.isLetter() }
        if (!isMetadata) {
          pendingItemName = cleanItemName(line)
        } else {
          pendingItemName = null
        }
        continue
      }

      val rawPriceToken = priceMatch.groupValues[1]
      var parsedPrice = parseRupiahNumber(rawPriceToken) ?: continue
      if (parsedPrice == 0L) continue

      val labelPart = line.substring(0, priceMatch.range.first).trim()
      val labelLower = labelPart.lowercase()

      if (pendingExtraType != null && (labelLower.isBlank() || labelLower == "rp" || labelLower == "rp.")) {
        when (pendingExtraType) {
          "TAX" -> taxAmount += abs(parsedPrice)
          "SERVICE" -> serviceAmount += abs(parsedPrice)
          "DISCOUNT" -> discountAmount += abs(parsedPrice)
        }
        pendingExtraType = null
        continue
      }
      pendingExtraType = null

      when {
        taxKeywords.any { labelLower.contains(it) } -> {
          taxAmount += abs(parsedPrice)
          inFooterSection = true
          pendingItemName = null
        }
        serviceKeywords.any { labelLower.contains(it) } -> {
          serviceAmount += abs(parsedPrice)
          inFooterSection = true
          pendingItemName = null
        }
        discountKeywords.any { labelLower.contains(it) } -> {
          discountAmount += abs(parsedPrice)
          inFooterSection = true
          pendingItemName = null
        }
        ignoreKeywords.any { lower.contains(it) } || footerTotalRegex.containsMatchIn(lower) -> {
          // Once Subtotal/Total/Payment appears (after at least 1 item), stop adding menu items
          if (items.isNotEmpty() && (lower.contains("total") || footerTotalRegex.containsMatchIn(lower))) {
            inFooterSection = true
          }
          pendingItemName = null
        }
        inFooterSection -> {
          // Ignore any remaining lines below Subtotal/Total that aren't tax/service/discount
          pendingItemName = null
        }
        else -> {
          if (abs(parsedPrice) < 100L) continue
          parsedPrice = snapOcrPriceNoise(abs(parsedPrice))

          // Check if labelPart is a qty + @unitPrice line (e.g. "1x @70.000", "3x 820. 000")
          val qtyUnitMatch = qtyAndUnitPriceRegex.matchEntire(labelPart)
          if (qtyUnitMatch != null || labelPart.isBlank()) {
            if (labelPart.isBlank() && pendingItemName == null) continue
            val qty = qtyUnitMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 99) ?: 1
            val itemName = pendingItemName ?: "Item ${items.size + 1}"
            pendingItemName = null

            // Cross-check unitPrice * qty if unitPrice was parsed cleanly
            val rawUnit = qtyUnitMatch?.groupValues?.get(2).orEmpty()
            val unitPrice = parseRupiahNumber(rawUnit)?.let { snapOcrPriceNoise(abs(it)) }
            val finalPrice = resolveTotalPrice(qty, unitPrice, parsedPrice)

            items.add(
              BillItem(
                name = itemName,
                quantity = qty,
                totalPrice = finalPrice,
              )
            )
          } else {
            // Single-line item: "2x Nasi Goreng Spesial 70.000"
            val (qty, cleanName) = extractQuantityAndName(labelPart)
            val digitCount = cleanName.count { it.isDigit() }
            val letterCount = cleanName.count { it.isLetter() }
            val isCorruptedLabel =
              cleanName.isBlank() ||
                letterCount == 0 ||
                (cleanName.length <= 2 && pendingItemName != null) ||
                (digitCount >= letterCount && pendingItemName != null)
            if (isCorruptedLabel) {
              // If labelPart was corrupted (e.g. "e" or "@7. B90"), use pendingItemName if available
              val fallbackName = pendingItemName
              pendingItemName = null
              if (!fallbackName.isNullOrBlank()) {
                items.add(
                  BillItem(
                    name = fallbackName,
                    quantity = qty,
                    totalPrice = parsedPrice,
                  )
                )
              }
              continue
            }
            pendingItemName = null
            items.add(
              BillItem(
                name = cleanName,
                quantity = qty,
                totalPrice = parsedPrice,
              )
            )
          }
        }
      }
    }

    if (taxAmount == 0L && taxPercentHint != null && items.isNotEmpty()) {
      val subtotal = items.sumOf { it.totalPrice }
      taxAmount = (subtotal * (taxPercentHint!! / 100.0)).roundToLong()
    }

    return ParsedReceipt(
      items = items,
      extras = BillExtras(
        taxAmount = taxAmount,
        serviceAmount = serviceAmount,
        discountAmount = discountAmount,
      ),
      rawLines = lines,
      detectedMerchant = detectedMerchant,
    )
  }

  private fun resolveTotalPrice(qty: Int, unitPrice: Long?, parsedTotal: Long): Long {
    if (unitPrice != null && unitPrice >= 500L && qty >= 1) {
      val expected = qty * unitPrice
      if (expected == parsedTotal) return parsedTotal
      // If unitPrice was misread with leading '8' instead of '@' (e.g. 870.000 -> 70.000)
      if (unitPrice > parsedTotal * 2) {
        val unitStr = unitPrice.toString()
        if (unitStr.startsWith("8") && unitStr.length >= 5) {
          val stripped = unitStr.drop(1).toLongOrNull()
          if (stripped != null && abs(qty * stripped - parsedTotal) <= 1000L && stripped % 500L == 0L) {
            return qty * stripped
          }
        }
        return parsedTotal
      }
      if (unitPrice > parsedTotal) return parsedTotal
      // If qty >= 2 and expected is within 25% of parsedTotal (e.g. 5 * 12.000 = 60.000 vs OCR 62.000), prefer expected
      if (qty >= 2 && expected % 500L == 0L && abs(expected - parsedTotal) <= (parsedTotal * 0.25).toLong().coerceAtLeast(3000L)) {
        return expected
      }
      if (abs(expected - parsedTotal) <= 1000L && expected % 500L == 0L) return expected
    }
    return parsedTotal
  }

  /**
   * Fixes common thermal-receipt OCR errors in Indonesian Rupiah amounts,
   * such as trailing "008" -> "000" (e.g. 60008 -> 60000).
   */
  private fun snapOcrPriceNoise(price: Long): Long {
    if (price >= 1000L && price % 1000L in 1L..9L) {
      return (price / 1000L) * 1000L
    }
    return price
  }

  private fun cleanItemName(raw: String): String {
    var s = raw.replace(Regex("""\s+"""), " ").trim(' ', '-', ':', '.', '*')
    s = embeddedQtyUnitRegex.replace(s, "").trim()
    leadingUnitPriceRegex.matchEntire(s)?.let { match ->
      val rest = match.groupValues[1].trim()
      if (rest.any { it.isLetter() }) s = rest
    }
    return s.trim(' ', '-', ':', '.', '*')
  }

  private fun extractQuantityAndName(rawLabel: String): Pair<Int, String> {
    val cleaned = cleanItemName(rawLabel)
    leadingQtyRegex.matchEntire(cleaned)?.let { match ->
      val qty = match.groupValues[1].toIntOrNull()?.coerceIn(1, 99) ?: 1
      val name = match.groupValues[2].trim()
      if (name.any { it.isLetter() }) return qty to name
    }
    inlineQtyRegex.matchEntire(cleaned)?.let { match ->
      val name = match.groupValues[1].trim()
      val qtyStr = match.groupValues[2].ifEmpty { match.groupValues[3] }
      val qty = qtyStr.toIntOrNull()?.coerceIn(1, 99) ?: 1
      if (name.any { it.isLetter() }) return qty to name
    }
    return 1 to cleaned
  }

  fun parseRupiahNumber(token: String): Long? {
    if (token.isBlank()) return null
    val trimmed = token.trim()
    val isNegative = trimmed.startsWith("-")
    val normalizedDigits =
      trimmed
        .mapNotNull { ch ->
          when {
            ch.isDigit() -> ch
            ch == 'Ø' || ch == 'ø' || ch == 'O' || ch == 'o' || ch == 'D' -> '0'
            ch == 'B' -> '0'
            else -> null
          }
        }
        .joinToString("")
    val value = normalizedDigits.toLongOrNull() ?: return null
    return if (isNegative) -value else value
  }
}
