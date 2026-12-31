package com.bagirata.app.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.bagirata.app.data.AiConfig
import com.bagirata.app.data.AiProvider
import com.bagirata.app.data.BagiRataBackendClient
import com.bagirata.app.data.CloudAiQuota
import com.bagirata.app.data.OpenRouterClient
import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.BillItem
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object GeminiReceiptScanner {

  private const val MODEL = "gemini-3.5-flash-lite"

  suspend fun scanReceipt(context: Context, uri: Uri, apiKey: String): Result<ParsedReceipt> =
    scanReceipt(context, uri, AiConfig(provider = AiProvider.GEMINI, geminiApiKey = apiKey))

  suspend fun scanReceipt(
    context: Context,
    uri: Uri,
    aiConfig: AiConfig,
    onQuotaUpdated: ((CloudAiQuota) -> Unit)? = null,
  ): Result<ParsedReceipt> =
    withContext(Dispatchers.IO) {
      runCatching {
        val base64Image =
          encodeReceiptJpegBase64(context, uri)
            ?: error("Gagal membaca gambar struk")

        if (aiConfig.provider == AiProvider.CLOUD) {
          val cloudResp =
            BagiRataBackendClient.scanReceiptProxy(
              baseUrl = aiConfig.effectiveBackendUrl,
              token = aiConfig.cloudAuthToken,
              imageBase64 = base64Image,
            )
          cloudResp.quota?.let { onQuotaUpdated?.invoke(it) }
          return@runCatching parseReceiptJson(cloudResp.rawJson)
        }

        val prompt =
          """
          Kamu adalah pembaca struk belanja/restoran Indonesia.
          Ekstrak semua item pesanan, jumlah (qty), harga total per baris item (dalam Rupiah integer tanpa titik/koma), nama restoran/merchant, pajak (tax/PB1/PPN), service charge, dan diskon.
          Perhatikan format struk 2 baris (mis. baris 1 nama menu, baris 2 '1x @70.000   70.000') -> harga item adalah total per item di sebelah kanan (70000), bukan harga satuan.
          Jangan masukkan Subtotal, Total, Tunai, Kembalian, atau QRIS sebagai item.
          """.trimIndent()

        if (aiConfig.provider == AiProvider.OPENROUTER) {
          val openRouterPrompt =
            """
            $prompt

            Kembalikan HANYA objek JSON valid dengan format persis berikut (tanpa markdown/teks lain):
            {"merchant": "nama restoran atau kosong", "items": [{"name": "nama menu", "quantity": 1, "total_price": 25000}], "tax": 0, "service": 0, "discount": 0}
            """.trimIndent()

          val contentParts =
            JSONArray()
              .put(JSONObject().put("type", "text").put("text", openRouterPrompt))
              .put(
                JSONObject()
                  .put("type", "image_url")
                  .put(
                    "image_url",
                    JSONObject().put("url", "data:image/jpeg;base64,$base64Image"),
                  )
              )

          val jsonText =
            OpenRouterClient.requestMultimodalJson(
              apiKey = aiConfig.openRouterApiKey,
              model = aiConfig.effectiveOpenRouterModel,
              contentParts = contentParts,
              temperature = 0.0,
              readTimeoutMs = 35_000,
            )
          return@runCatching parseReceiptJson(jsonText)
        }

        val apiKey = aiConfig.geminiApiKey

        val responseSchema =
          JSONObject().apply {
            put("type", "OBJECT")
            put(
              "properties",
              JSONObject().apply {
                put("merchant", JSONObject().put("type", "STRING"))
                put(
                  "items",
                  JSONObject().apply {
                    put("type", "ARRAY")
                    put(
                      "items",
                      JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                          "properties",
                          JSONObject().apply {
                            put("name", JSONObject().put("type", "STRING"))
                            put("quantity", JSONObject().put("type", "INTEGER"))
                            put("total_price", JSONObject().put("type", "INTEGER"))
                          },
                        )
                        put("required", JSONArray(listOf("name", "quantity", "total_price")))
                      },
                    )
                  },
                )
                put("tax", JSONObject().put("type", "INTEGER"))
                put("service", JSONObject().put("type", "INTEGER"))
                put("discount", JSONObject().put("type", "INTEGER"))
              },
            )
            put("required", JSONArray(listOf("items", "tax", "service", "discount")))
          }

        val requestBody =
          JSONObject().apply {
            put(
              "contents",
              JSONArray().put(
                JSONObject().put(
                  "parts",
                  JSONArray()
                    .put(JSONObject().put("text", prompt))
                    .put(
                      JSONObject().put(
                        "inline_data",
                        JSONObject()
                          .put("mime_type", "image/jpeg")
                          .put("data", base64Image),
                      )
                    ),
                )
              ),
            )
            put(
              "generationConfig",
              JSONObject()
                .put("temperature", 0.0)
                .put("responseMimeType", "application/json")
                .put("responseSchema", responseSchema),
            )
          }

        val endpoint =
          URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent?key=$apiKey")
        val conn =
          (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
          }

        conn.outputStream.use { os ->
          os.write(requestBody.toString().toByteArray(Charsets.UTF_8))
        }

        val statusCode = conn.responseCode
        val responseStream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
        val responseText = responseStream?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()

        if (statusCode !in 200..299) {
          val errMsg =
            runCatching { JSONObject(responseText).getJSONObject("error").getString("message") }
              .getOrDefault("HTTP $statusCode")
          error("Gemini API error: $errMsg")
        }

        parseGeminiResponse(responseText)
      }
    }

  internal fun parseGeminiResponse(responseText: String): ParsedReceipt {
    val root = JSONObject(responseText)
    val candidates = root.getJSONArray("candidates")
    val content = candidates.getJSONObject(0).getJSONObject("content")
    val parts = content.getJSONArray("parts")
    val jsonText = parts.getJSONObject(0).getString("text").trim()
    return parseReceiptJson(jsonText)
  }

  internal fun parseReceiptJson(jsonText: String): ParsedReceipt {
    val data = JSONObject(jsonText)
    val merchant = data.optString("merchant", "").trim().takeIf { it.isNotBlank() }
    val tax = data.optLong("tax", 0L).coerceAtLeast(0L)
    val service = data.optLong("service", 0L).coerceAtLeast(0L)
    val discount = data.optLong("discount", 0L).coerceAtLeast(0L)

    val blockedItemNames =
      listOf("subtotal", "sub total", "total", "grand total", "tax", "pb1", "ppn", "pajak", "service", "diskon", "discount", "tunai", "cash", "kembalian", "change", "qris", "other")

    val itemsArray = data.optJSONArray("items") ?: JSONArray()
    val items = mutableListOf<BillItem>()
    for (i in 0 until itemsArray.length()) {
      val obj = itemsArray.getJSONObject(i)
      val name = obj.optString("name", "").trim()
      val nameLower = name.lowercase()
      val qty = obj.optInt("quantity", 1).coerceAtLeast(1)
      val totalPrice = obj.optLong("total_price", 0L).coerceAtLeast(0L)
      val isSummaryLine = blockedItemNames.any { nameLower == it || nameLower.startsWith("$it ") }
      if (name.isNotBlank() && totalPrice > 0L && !isSummaryLine) {
        items.add(BillItem(name = name, quantity = qty, totalPrice = totalPrice))
      }
    }

    return ParsedReceipt(
      items = items,
      extras = BillExtras(taxAmount = tax, serviceAmount = service, discountAmount = discount),
      rawLines = listOf(jsonText),
      detectedMerchant = merchant,
    )
  }

  private fun encodeReceiptJpegBase64(context: Context, uri: Uri): String? {
    val rotation =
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
      context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        ?: return null

    val oriented =
      if (rotation != 0f) {
        val m = Matrix().apply { postRotate(rotation) }
        Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true).also {
          if (it !== decoded) decoded.recycle()
        }
      } else {
        decoded
      }

    val maxDim = 1600
    val scaled =
      if (oriented.width > maxDim || oriented.height > maxDim) {
        val scale = maxDim.toFloat() / maxOf(oriented.width, oriented.height)
        Bitmap.createScaledBitmap(
          oriented,
          (oriented.width * scale).toInt(),
          (oriented.height * scale).toInt(),
          true,
        ).also {
          if (it !== oriented) oriented.recycle()
        }
      } else {
        oriented
      }

    val baos = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 88, baos)
    scaled.recycle()
    return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
  }
}
