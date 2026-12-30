package com.bagirata.app.whatsapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.bagirata.app.R
import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.PaymentProfile
import com.bagirata.app.model.PersonBillSummary
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Renders a crisp, shareable fintech summary receipt card PNG (1080px wide)
 * ready to be shared directly into WhatsApp groups or social chats.
 */
object ReceiptCardRenderer {

  private val avatarColors =
    listOf(
      Color.parseColor("#0284C7"),
      Color.parseColor("#F97316"),
      Color.parseColor("#16A34A"),
      Color.parseColor("#7C3AED"),
      Color.parseColor("#0D9488"),
      Color.parseColor("#E11D48"),
    )

  fun renderSummaryCardUri(
    context: Context,
    billTitle: String,
    summaries: List<PersonBillSummary>,
    extras: BillExtras,
    grandTotal: Long,
    paymentProfile: PaymentProfile?,
  ): Uri? =
    runCatching {
      val width = 1080
      val margin = 56f
      val cardPadding = 48f
      val rowHeight = 112f

      val activeAccounts =
        if (paymentProfile?.includeInWhatsApp == true) paymentProfile.activeAccounts else emptyList()

      val headerHeight = 290f
      val peopleSectionHeight = (summaries.size.coerceAtLeast(1) * rowHeight) + 84f
      val extrasLines =
        (if (extras.taxAmount > 0L) 1 else 0) +
          (if (extras.serviceAmount > 0L) 1 else 0) +
          (if (extras.discountAmount > 0L) 1 else 0)
      val totalsHeight = 175f + (extrasLines * 44f)
      val paymentHeight = if (activeAccounts.isNotEmpty()) 110f + (activeAccounts.size * 52f) else 0f
      val footerHeight = 110f

      val totalHeight = (headerHeight + peopleSectionHeight + totalsHeight + paymentHeight + footerHeight + margin * 2).toInt()

      val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bitmap)

      // Soft cool-white canvas background
      val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EFF5FC") }
      canvas.drawRect(0f, 0f, width.toFloat(), totalHeight.toFloat(), bgPaint)

      // Main white rounded receipt card
      val cardRect = RectF(margin, margin, width - margin, totalHeight - margin)
      val shadowPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.WHITE
          setShadowLayer(28f, 0f, 10f, Color.parseColor("#220F172A"))
        }
      canvas.drawRoundRect(cardRect, 40f, 40f, shadowPaint)

      // Top brand blue-to-coral accent bar
      val accentRect = RectF(cardRect.left, cardRect.top, cardRect.right, cardRect.top + 18f)
      val accentPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader =
            LinearGradient(
              accentRect.left,
              0f,
              accentRect.right,
              0f,
              intArrayOf(Color.parseColor("#0EA5E9"), Color.parseColor("#0284C7"), Color.parseColor("#F97316")),
              null,
              Shader.TileMode.CLAMP,
            )
        }
      canvas.save()
      val clipPath = android.graphics.Path().apply { addRoundRect(cardRect, 40f, 40f, android.graphics.Path.Direction.CW) }
      canvas.clipPath(clipPath)
      canvas.drawRect(accentRect, accentPaint)
      canvas.restore()

      val contentLeft = cardRect.left + cardPadding
      val contentRight = cardRect.right - cardPadding
      var y = cardRect.top + 56f

      // Draw crisp transparent BagiRata logo
      val logoBmp = BitmapFactory.decodeResource(context.resources, R.drawable.bagirata_logo)
      if (logoBmp != null) {
        val targetH = 84f
        val targetW = targetH * (logoBmp.width.toFloat() / logoBmp.height.toFloat())
        val dst = RectF(contentLeft, y, contentLeft + targetW, y + targetH)
        canvas.drawBitmap(logoBmp, Rect(0, 0, logoBmp.width, logoBmp.height), dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        logoBmp.recycle()
      }

      // Date badge top-right
      val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())
      val mutedPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#64748B")
          textSize = 30f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
      val dateWidth = mutedPaint.measureText(dateStr)
      canvas.drawText(dateStr, contentRight - dateWidth, y + 52f, mutedPaint)

      y += 126f

      // Bill Title
      val titlePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#0F172A")
          textSize = 48f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
      canvas.drawText(billTitle.ifBlank { "Split Bill BagiRata" }, contentLeft, y, titlePaint)
      y += 44f
      canvas.drawText("Ringkasan Patungan • ${summaries.size} Orang", contentLeft, y, mutedPaint)
      y += 38f

      // Divider
      val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 3f }
      canvas.drawLine(contentLeft, y, contentRight, y, dividerPaint)
      y += 50f

      // People breakdown rows
      val namePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#0F172A")
          textSize = 36f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
      val subPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#64748B")
          textSize = 27f
        }
      val pricePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#0284C7")
          textSize = 38f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
          textAlign = Paint.Align.RIGHT
        }
      val avatarTextPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.WHITE
          textSize = 34f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
          textAlign = Paint.Align.CENTER
        }

      for (s in summaries) {
        val colorIdx = abs(s.person.name.trim().lowercase().hashCode()) % avatarColors.size
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = avatarColors[colorIdx] }
        val cx = contentLeft + 34f
        val cy = y + 18f
        canvas.drawCircle(cx, cy, 34f, circlePaint)
        val initial = s.person.name.firstOrNull()?.uppercase() ?: "?"
        canvas.drawText(initial, cx, cy + 12f, avatarTextPaint)

        val statusTag = if (s.person.isPaid) "  • Lunas ✓" else ""
        canvas.drawText("${s.person.name}$statusTag", contentLeft + 88f, y + 14f, namePaint)

        val itemSummary =
          if (s.items.isEmpty()) "Belum ada item"
          else s.items.take(2).joinToString(", ") { it.item.name } + if (s.items.size > 2) " +${s.items.size - 2}" else ""
        canvas.drawText(itemSummary, contentLeft + 88f, y + 52f, subPaint)

        canvas.drawText(Formatters.formatRupiah(s.grandTotal), contentRight, y + 26f, pricePaint)
        y += rowHeight
      }

      y += 12f
      canvas.drawLine(contentLeft, y, contentRight, y, dividerPaint)
      y += 46f

      // Extras & Grand Total box
      val rightSubPaint = Paint(subPaint).apply { textAlign = Paint.Align.RIGHT; color = Color.parseColor("#334155") }
      if (extras.taxAmount > 0L) {
        canvas.drawText("Pajak / PB1", contentLeft, y, subPaint)
        canvas.drawText(Formatters.formatRupiah(extras.taxAmount), contentRight, y, rightSubPaint)
        y += 44f
      }
      if (extras.serviceAmount > 0L) {
        canvas.drawText("Service Charge", contentLeft, y, subPaint)
        canvas.drawText(Formatters.formatRupiah(extras.serviceAmount), contentRight, y, rightSubPaint)
        y += 44f
      }
      if (extras.discountAmount > 0L) {
        canvas.drawText("Diskon", contentLeft, y, subPaint)
        canvas.drawText("-${Formatters.formatRupiah(extras.discountAmount)}", contentRight, y, rightSubPaint)
        y += 44f
      }

      val totalBox = RectF(contentLeft, y, contentRight, y + 108f)
      val totalBoxPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader =
            LinearGradient(
              totalBox.left,
              0f,
              totalBox.right,
              0f,
              Color.parseColor("#0EA5E9"),
              Color.parseColor("#0369A1"),
              Shader.TileMode.CLAMP,
            )
        }
      canvas.drawRoundRect(totalBox, 24f, 24f, totalBoxPaint)

      val totalLabelPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.WHITE
          textSize = 34f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
      val totalValPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.WHITE
          textSize = 44f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
          textAlign = Paint.Align.RIGHT
        }
      canvas.drawText("Total Struk", totalBox.left + 32f, totalBox.centerY() + 12f, totalLabelPaint)
      canvas.drawText(Formatters.formatRupiah(grandTotal), totalBox.right - 32f, totalBox.centerY() + 15f, totalValPaint)
      y += 144f

      // Payment accounts footer
      if (activeAccounts.isNotEmpty()) {
        val payBox = RectF(contentLeft, y, contentRight, y + 70f + activeAccounts.size * 50f)
        val payBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F0F9FF") }
        canvas.drawRoundRect(payBox, 20f, 20f, payBg)
        val payTitlePaint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0369A1")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
          }
        var py = payBox.top + 48f
        canvas.drawText("Transfer ke:", payBox.left + 28f, py, payTitlePaint)
        py += 46f
        val payItemPaint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 29f
          }
        for (acc in activeAccounts) {
          val holder = acc.accountHolder.takeIf { it.isNotBlank() }?.let { " (a.n. $it)" }.orEmpty()
          canvas.drawText("• ${acc.provider}: ${acc.accountNumber}$holder", payBox.left + 28f, py, payItemPaint)
          py += 48f
        }
        y = payBox.bottom + 36f
      }

      // Footer tagline
      val footerPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#94A3B8")
          textSize = 26f
          textAlign = Paint.Align.CENTER
        }
      canvas.drawText("Dibuat dengan BagiRata • Split Bill Jadi Mudah", width / 2f, cardRect.bottom - 38f, footerPaint)

      val imagesDir = File(context.cacheDir, "images").apply { mkdirs() }
      val outFile = File(imagesDir, "bagirata_summary_card.png")
      outFile.outputStream().use { os ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 95, os)
      }
      bitmap.recycle()
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }.getOrNull()
}
