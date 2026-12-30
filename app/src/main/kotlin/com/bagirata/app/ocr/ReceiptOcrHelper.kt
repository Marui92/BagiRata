package com.bagirata.app.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.suspendCancellableCoroutine

object ReceiptOcrHelper {

  suspend fun scanReceiptFromUri(context: Context, uri: Uri): Result<ParsedReceipt> {
    return runCatching {
      val preprocessed = loadHighContrastBitmap(context, uri)
      val image =
        if (preprocessed != null) {
          InputImage.fromBitmap(preprocessed, 0)
        } else {
          InputImage.fromFilePath(context, uri)
        }
      val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
      val visionText =
        suspendCancellableCoroutine { continuation ->
          recognizer
            .process(image)
            .addOnSuccessListener { result -> continuation.resume(result) }
            .addOnFailureListener { error -> continuation.resumeWithException(error) }
        }
      val mergedLines = mergeLinesByRow(visionText)
      preprocessed?.recycle()
      ReceiptParser.parse(mergedLines)
    }
  }

  private fun loadHighContrastBitmap(context: Context, uri: Uri): Bitmap? {
    return runCatching {
      val rotationDegrees =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          val exif = ExifInterface(stream)
          when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
          }
        } ?: 0f

      val decoded =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream)
        } ?: return null

      val original =
        if (rotationDegrees != 0f) {
          val matrix = Matrix().apply { postRotate(rotationDegrees) }
          val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
          if (rotated !== decoded) decoded.recycle()
          rotated
        } else {
          decoded
        }

      // Scale to ~1600px width for crisp ML Kit character recognition
      val targetWidth = 1600
      val scaled =
        if (original.width < targetWidth) {
          val ratio = targetWidth.toFloat() / original.width
          Bitmap.createScaledBitmap(original, targetWidth, (original.height * ratio).toInt(), true)
        } else {
          original
        }

      val result = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(result)
      val paint = Paint()

      // Grayscale + contrast boost (1.45x) to sharpen faded thermal receipt ink
      val contrast = 1.45f
      val translate = (-0.5f * contrast + 0.5f) * 255f
      val cm =
        ColorMatrix().apply {
          setSaturation(0f)
          postConcat(
            ColorMatrix(
              floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
              )
            )
          )
        }
      paint.colorFilter = ColorMatrixColorFilter(cm)
      canvas.drawBitmap(scaled, 0f, 0f, paint)

      if (scaled !== original) scaled.recycle()
      original.recycle()
      result
    }.getOrNull()
  }

  /**
   * Reconstructs horizontal receipt rows from ML Kit lines.
   * - Lines in the SAME horizontal column (overlapping X ranges) are only merged if nearly identical Y,
   *   preventing stacked lines like "Sate Kambing" and "1x @70.000" from merging together.
   * - Lines in DIFFERENT columns (no X overlap, e.g. left item/qty and right price) allow larger Y tolerance
   *   to handle tilted receipt photos.
   */
  private fun mergeLinesByRow(visionText: Text): List<String> {
    data class PositionedLine(
      val text: String,
      val centerY: Int,
      val leftX: Int,
      val rightX: Int,
      val height: Int,
    )

    val allLines =
      visionText.textBlocks.flatMap { block ->
        block.lines.mapNotNull { line ->
          val box = line.boundingBox ?: return@mapNotNull null
          PositionedLine(
            text = line.text.trim(),
            centerY = box.centerY(),
            leftX = box.left,
            rightX = box.right,
            height = box.height().coerceAtLeast(12),
          )
        }
      }

    if (allLines.isEmpty()) return emptyList()

    val sortedByY = allLines.sortedBy { it.centerY }
    val rows = mutableListOf<MutableList<PositionedLine>>()

    for (line in sortedByY) {
      var bestRow: MutableList<PositionedLine>? = null
      var bestDelta = Double.MAX_VALUE

      for (row in rows) {
        val avgY = row.map { it.centerY }.average()
        val avgHeight = row.map { it.height }.average()
        val overlapsX =
          row.any { existing ->
            val overlap = min(existing.rightX, line.rightX) - max(existing.leftX, line.leftX)
            val minWidth = min(existing.rightX - existing.leftX, line.rightX - line.leftX).coerceAtLeast(1)
            overlap > minWidth * 0.25
          }

        val tolerance =
          if (overlapsX) {
            (avgHeight * 0.35).coerceIn(6.0, 16.0)
          } else {
            (avgHeight * 1.45).coerceIn(18.0, 65.0)
          }

        val delta = abs(line.centerY - avgY)
        if (delta <= tolerance && delta < bestDelta) {
          bestDelta = delta
          bestRow = row
        }
      }

      if (bestRow != null) {
        bestRow.add(line)
      } else {
        rows.add(mutableListOf(line))
      }
    }

    return rows
      .sortedBy { row -> row.map { it.centerY }.average() }
      .map { row -> row.sortedBy { it.leftX }.joinToString(" ") { it.text } }
  }
}
