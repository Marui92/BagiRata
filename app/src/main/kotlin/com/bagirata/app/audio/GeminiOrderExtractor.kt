package com.bagirata.app.audio

import android.util.Base64
import com.bagirata.app.model.ExtractedAudioOrders
import com.bagirata.app.model.ExtractedOrderEntry
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object GeminiOrderExtractor {
  private const val MODEL = "gemini-3.5-flash-lite"

  suspend fun extractOrdersFromAudio(
    audioFile: File,
    knownPersonNames: List<String>,
    apiKey: String,
  ): Result<ExtractedAudioOrders> =
    withContext(Dispatchers.IO) {
      runCatching {
        if (!audioFile.exists() || audioFile.length() == 0L) {
          error("File rekaman audio kosong")
        }
        val base64Audio = Base64.encodeToString(audioFile.readBytes(), Base64.NO_WRAP)

        val knownNamesSection =
          if (knownPersonNames.isNotEmpty()) {
            "Daftar peserta yang sudah terdaftar di sesi ini: ${knownPersonNames.joinToString(", ")}. " +
              "Jika nama yang disebut mirip/cocok dengan daftar tersebut, WAJIB gunakan ejaan nama persis seperti di daftar."
          } else {
            "Belum ada peserta terdaftar. Ekstrak nama orang yang disebut di audio dengan kapitalisasi rapi."
          }

        val prompt =
          """
          Kamu adalah asisten pencatat pesanan makan bareng di restoran Indonesia.
          Dengarkan rekaman audio ini dan ekstrak semua pesanan makanan/minuman beserta siapa yang memesannya.
          $knownNamesSection

          Aturan penting:
          - Jika 1 menu dipesan oleh beberapa orang secara patungan/sharing (mis. "pizza sharing buat Budi, Ani, Reza" atau "sate barengan semua"), set is_shared = true dan masukkan semua nama ke person_names.
          - Jika seseorang memesan lebih dari 1 porsi untuk dirinya sendiri (mis. "Budi es teh 2"), set quantity = 2, is_shared = false, person_names = ["Budi"].
          - Jika 2 orang masing-masing memesan menu yang sama (mis. "Budi sama Ani masing-masing nasi goreng"), buat 2 entri terpisah (Budi qty 1, Ani qty 1) ATAU jika patungan 1 porsi bareng set is_shared = true.
          - Jika ada pesanan yang tidak jelas siapa pemesannya, biarkan person_names = [].
          - Sertakan ringkasan transkrip singkat dalam Bahasa Indonesia di field transcript.
          """.trimIndent()

        val responseSchema =
          JSONObject().apply {
            put("type", "OBJECT")
            put(
              "properties",
              JSONObject().apply {
                put("transcript", JSONObject().put("type", "STRING"))
                put(
                  "orders",
                  JSONObject().apply {
                    put("type", "ARRAY")
                    put(
                      "items",
                      JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                          "properties",
                          JSONObject().apply {
                            put("item_name", JSONObject().put("type", "STRING"))
                            put("quantity", JSONObject().put("type", "INTEGER"))
                            put(
                              "person_names",
                              JSONObject().apply {
                                put("type", "ARRAY")
                                put("items", JSONObject().put("type", "STRING"))
                              },
                            )
                            put("is_shared", JSONObject().put("type", "BOOLEAN"))
                          },
                        )
                        put("required", JSONArray(listOf("item_name", "quantity", "person_names", "is_shared")))
                      },
                    )
                  },
                )
              },
            )
            put("required", JSONArray(listOf("transcript", "orders")))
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
                          .put("mime_type", "audio/mp4")
                          .put("data", base64Audio),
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
            readTimeout = 45_000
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

        parseGeminiOrderResponse(responseText)
      }
    }

  internal fun parseGeminiOrderResponse(responseText: String): ExtractedAudioOrders {
    val root = JSONObject(responseText)
    val candidates = root.getJSONArray("candidates")
    val content = candidates.getJSONObject(0).getJSONObject("content")
    val parts = content.getJSONArray("parts")
    val jsonText = parts.getJSONObject(0).getString("text").trim()

    val data = JSONObject(jsonText)
    val transcript = data.optString("transcript", "").trim()
    val ordersArr = data.optJSONArray("orders") ?: JSONArray()

    val orders = mutableListOf<ExtractedOrderEntry>()
    for (i in 0 until ordersArr.length()) {
      val obj = ordersArr.getJSONObject(i)
      val itemName = obj.optString("item_name", "").trim()
      if (itemName.isBlank()) continue
      val qty = obj.optInt("quantity", 1).coerceIn(1, 99)
      val isShared = obj.optBoolean("is_shared", false)
      val namesArr = obj.optJSONArray("person_names") ?: JSONArray()
      val names = mutableListOf<String>()
      for (j in 0 until namesArr.length()) {
        val n = namesArr.optString(j, "").trim()
        if (n.isNotBlank() && names.none { it.equals(n, ignoreCase = true) }) {
          names.add(n)
        }
      }
      orders.add(
        ExtractedOrderEntry(
          itemName = itemName,
          quantity = qty,
          personNames = names,
          isShared = isShared || names.size > 1,
        )
      )
    }

    return ExtractedAudioOrders(
      transcript = transcript,
      orders = orders,
    )
  }
}

/**
 * Simple rule-based fallback parser for Indonesian speech transcripts when Gemini API Key is absent.
 * Handles common patterns such as:
 * - "Budi pesan nasi goreng 1 sama es teh 2, Ani ayam bakar"
 * - "Pizza sharing buat Budi dan Ani"
 */
object OfflineTranscriptOrderParser {

  private val numberWords =
    mapOf(
      "satu" to 1,
      "se" to 1,
      "dua" to 2,
      "tiga" to 3,
      "empat" to 4,
      "lima" to 5,
      "enam" to 6,
      "tujuh" to 7,
      "delapan" to 8,
      "sembilan" to 9,
      "sepuluh" to 10,
    )

  private val orderVerbRegex = Regex("""\b(?:pesan|pesen|order|mau|beli|ambil|makan|minum)\b""", RegexOption.IGNORE_CASE)
  private val sharedKeywordRegex = Regex("""\b(?:sharing|patungan|bareng|barengan|berdua|bertiga|berempat|semua)\b""", RegexOption.IGNORE_CASE)
  private val leadingQtyRegex = Regex("""^(\d{1,2})\s*(?:x|porsi|gelas|botol|buah|pcs)?\s+(.+)$""", RegexOption.IGNORE_CASE)
  private val trailingQtyRegex = Regex("""^(.+?)\s+(\d{1,2})\s*(?:x|porsi|gelas|botol|buah|pcs)?$""", RegexOption.IGNORE_CASE)

  fun parse(transcript: String, knownPersonNames: List<String>): ExtractedAudioOrders {
    val cleanTranscript = transcript.trim()
    if (cleanTranscript.isBlank()) {
      return ExtractedAudioOrders(transcript = "", orders = emptyList())
    }

    val clauses =
      cleanTranscript
        .split(Regex("""[,;.\n]+|\blalu\b|\bterus\b|\btrus\b""", RegexOption.IGNORE_CASE))
        .map { it.trim() }
        .filter { it.isNotBlank() }

    val extracted = mutableListOf<ExtractedOrderEntry>()
    var activePersonNames: List<String> = emptyList()

    for (clause in clauses) {
      val isSharedClause = sharedKeywordRegex.containsMatchIn(clause)
      val matchedKnown = findMentionedNames(clause, knownPersonNames)

      // Check "<Menu> sharing buat/untuk <Names>"
      val sharingForMatch =
        Regex("""^(.+?)\s+(?:sharing|patungan|bareng(?:an)?)\s+(?:buat|untuk|oleh)?\s*(.+)$""", RegexOption.IGNORE_CASE)
          .find(clause)
      if (sharingForMatch != null) {
        val rawMenu = sharingForMatch.groupValues[1].trim()
        val rawWho = sharingForMatch.groupValues[2].trim()
        val people =
          if (rawWho.contains("semua", ignoreCase = true) && knownPersonNames.isNotEmpty()) {
            knownPersonNames
          } else {
            val fromKnown = findMentionedNames(rawWho, knownPersonNames)
            fromKnown.ifEmpty { splitRawPersonNames(rawWho) }
          }
        val (qty, menuName) = extractQtyAndMenu(rawMenu)
        if (menuName.isNotBlank()) {
          extracted.add(
            ExtractedOrderEntry(
              itemName = menuName,
              quantity = qty,
              personNames = people,
              isShared = true,
            )
          )
        }
        continue
      }

      // Check "<Person> pesan/pesen/mau <Items>"
      val verbMatch = orderVerbRegex.find(clause)
      if (verbMatch != null) {
        val beforeVerb = clause.substring(0, verbMatch.range.first).trim()
        val afterVerb = clause.substring(verbMatch.range.last + 1).trim()
        val people =
          if (beforeVerb.isNotBlank()) {
            val fromKnown = findMentionedNames(beforeVerb, knownPersonNames)
            fromKnown.ifEmpty { splitRawPersonNames(beforeVerb) }
          } else {
            activePersonNames
          }
        if (people.isNotEmpty()) activePersonNames = people
        addItemsFromFragment(afterVerb, people, isSharedClause || people.size > 1, extracted)
        continue
      }

      // Check leading known person name without verb, e.g. "Ani ayam bakar sama es jeruk"
      val leadingKnown =
        knownPersonNames.firstOrNull { name ->
          Regex("""^${Regex.escape(name)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(clause)
        }
      if (leadingKnown != null) {
        activePersonNames = listOf(leadingKnown)
        val rest = clause.drop(leadingKnown.length).trim(' ', ':', '-')
        addItemsFromFragment(rest, activePersonNames, isSharedClause, extracted)
        continue
      }

      // Otherwise treat clause as items for the active person(s) or detected names
      val targetPeople = if (matchedKnown.isNotEmpty()) matchedKnown else activePersonNames
      addItemsFromFragment(clause, targetPeople, isSharedClause || targetPeople.size > 1, extracted)
    }

    return ExtractedAudioOrders(transcript = cleanTranscript, orders = extracted)
  }

  private fun addItemsFromFragment(
    fragment: String,
    people: List<String>,
    isShared: Boolean,
    out: MutableList<ExtractedOrderEntry>,
  ) {
    val itemParts =
      fragment
        .split(Regex("""\bsama\b|\bdan\b|\bplus\b|\b&\b""", RegexOption.IGNORE_CASE))
        .map { it.trim() }
        .filter { it.isNotBlank() }

    for (part in itemParts) {
      val (qty, name) = extractQtyAndMenu(part)
      if (name.length >= 2) {
        out.add(
          ExtractedOrderEntry(
            itemName = name,
            quantity = qty,
            personNames = people,
            isShared = isShared,
          )
        )
      }
    }
  }

  private fun extractQtyAndMenu(raw: String): Pair<Int, String> {
    var text =
      raw
        .replace(sharedKeywordRegex, " ")
        .replace(Regex("""\s+"""), " ")
        .trim(' ', '-', ':', '.')

    leadingQtyRegex.matchEntire(text)?.let { m ->
      val qty = m.groupValues[1].toIntOrNull()?.coerceIn(1, 99) ?: 1
      val name = m.groupValues[2].trim()
      if (name.any { it.isLetter() }) return qty to capitalizeWords(name)
    }

    trailingQtyRegex.matchEntire(text)?.let { m ->
      val name = m.groupValues[1].trim()
      val qty = m.groupValues[2].toIntOrNull()?.coerceIn(1, 99) ?: 1
      if (name.any { it.isLetter() }) return qty to capitalizeWords(name)
    }

    // Check trailing Indonesian number word e.g. "es teh dua"
    val tokens = text.split(" ")
    if (tokens.size >= 2) {
      val lastWordQty = numberWords[tokens.last().lowercase()]
      if (lastWordQty != null) {
        val name = tokens.dropLast(1).joinToString(" ").trim()
        if (name.any { it.isLetter() }) return lastWordQty to capitalizeWords(name)
      }
      val firstWordQty = numberWords[tokens.first().lowercase()]
      if (firstWordQty != null) {
        val name = tokens.drop(1).joinToString(" ").trim()
        if (name.any { it.isLetter() }) return firstWordQty to capitalizeWords(name)
      }
    }

    return 1 to capitalizeWords(text)
  }

  private fun findMentionedNames(text: String, knownNames: List<String>): List<String> {
    return knownNames.filter { name ->
      val firstWord = name.trim().substringBefore(" ")
      Regex("""\b${Regex.escape(name)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) ||
        (firstWord.length >= 3 && Regex("""\b${Regex.escape(firstWord)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(text))
    }
  }

  private fun splitRawPersonNames(raw: String): List<String> {
    return raw
      .split(Regex("""\bdan\b|\bsama\b|&|,""", RegexOption.IGNORE_CASE))
      .map { it.trim(' ', '-', ':') }
      .filter { it.length >= 2 && it.any { ch -> ch.isLetter() } }
      .map { capitalizeWords(it) }
  }

  private fun capitalizeWords(text: String): String {
    return text.split(" ").filter { it.isNotBlank() }.joinToString(" ") { word ->
      word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
  }
}
