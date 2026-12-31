package com.bagirata.app.audio

import android.util.Base64
import com.bagirata.app.data.AiConfig
import com.bagirata.app.data.AiProvider
import com.bagirata.app.data.BagiRataBackendClient
import com.bagirata.app.data.CloudAiQuota
import com.bagirata.app.data.OpenRouterClient
import com.bagirata.app.model.ExtractedAudioOrders
import com.bagirata.app.model.ExtractedOrderEntry
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Matches spoken Indonesian names against registered participants/contacts cleanly:
 * - Strips honorifics/fillers ("Mas", "Mbak", "Kak", "Pak", "Bu", "Si", "Untuk", "Buat", etc.)
 * - Normalizes Indonesian phonetic spellings ("Rizki"/"Rizky"/"Riski"/"Rizqi", "Candra"/"Chandra", "Anisa"/"Annisa", "Fajar"/"Fadjar")
 * - Matches any token of a full contact name (e.g. "Rizki" -> "Muhammad Rizky Pristian")
 * - Uses safe Levenshtein tolerance without falsely merging distinct short names (e.g. "Ani" != "Ari")
 */
object PersonNameMatcher {

  internal val leadingFillers =
    setOf(
      "mas", "mbak", "mba", "kak", "kakak", "bang", "abang", "pak", "bapak",
      "bu", "ibu", "om", "tante", "si", "bro", "sis", "ko", "koko", "ci", "cici",
      "untuk", "buat", "punya", "pesanan", "orderan", "dari", "kalau", "kalo",
      "yang", "pertama", "kedua", "ketiga", "nah", "oke", "ok", "ya", "yah",
      "terus", "trus", "lalu", "sama", "dan", "juga", "atas", "nama", "nih", "tuh",
    )

  fun cleanSpokenName(raw: String): String {
    val tokens =
      raw
        .replace(Regex("""[^a-zA-Z0-9\s']"""), " ")
        .trim()
        .split(Regex("""\s+"""))
        .filter { it.isNotBlank() }
        .toMutableList()

    while (tokens.isNotEmpty() && tokens.first().lowercase() in leadingFillers) {
      tokens.removeAt(0)
    }
    while (tokens.isNotEmpty() && tokens.last().lowercase() in leadingFillers) {
      tokens.removeAt(tokens.lastIndex)
    }

    return tokens.joinToString(" ") { word ->
      word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
  }

  /**
   * Finds the best matching registered name from [candidates], or returns null if [spokenRaw]
   * appears to be a distinct person not yet registered.
   */
  fun <T> findBestMatch(
    spokenRaw: String,
    candidates: List<T>,
    nameSelector: (T) -> String,
  ): T? {
    val cleanedSpoken = cleanSpokenName(spokenRaw)
    if (cleanedSpoken.isBlank()) return null

    val spokenPhoneticFull = phoneticKey(cleanedSpoken)
    val spokenTokens = cleanedSpoken.split(" ").map { phoneticKey(it) }.filter { it.length >= 2 }
    if (spokenTokens.isEmpty()) return null

    var bestCandidate: T? = null
    var bestScore = 0.0

    for (candidate in candidates) {
      val candName = nameSelector(candidate).trim()
      if (candName.isBlank()) continue
      val candPhoneticFull = phoneticKey(candName)
      val candTokens = candName.split(Regex("""\s+""")).map { phoneticKey(it) }.filter { it.length >= 2 }

      // 1. Exact full name match (case-insensitive or phonetic)
      if (candName.equals(cleanedSpoken, ignoreCase = true) || candPhoneticFull == spokenPhoneticFull) {
        return candidate
      }

      // 2. Exact phonetic match on any token (e.g. "Rizki" matches "Muhammad Rizky Pristian")
      val exactTokenHit =
        spokenTokens.any { st ->
          st.length >= 3 && candTokens.any { ct -> ct == st }
        }
      if (exactTokenHit) {
        val score = if (candTokens.firstOrNull() == spokenTokens.firstOrNull()) 0.96 else 0.92
        if (score > bestScore) {
          bestScore = score
          bestCandidate = candidate
        }
        continue
      }

      // 3. Safe fuzzy match for longer names (e.g. "Dimas" vs "Dimaz"/"Dima", "Pristian" vs "Pristyan")
      for (st in spokenTokens) {
        if (st.length < 4) continue
        for (ct in candTokens) {
          if (ct.length < 4) continue
          val dist = levenshtein(st, ct)
          val maxAllowed = if (min(st.length, ct.length) >= 7) 2 else 1
          val sameStart = st.first() == ct.first()
          if (dist <= maxAllowed && (sameStart || min(st.length, ct.length) >= 6)) {
            val score = 1.0 - (dist.toDouble() / maxOf(st.length, ct.length).toDouble())
            if (score >= 0.78 && score > bestScore) {
              bestScore = score
              bestCandidate = candidate
            }
          }
        }
      }
    }

    return bestCandidate
  }

  internal fun phoneticKey(raw: String): String {
    var s = raw.lowercase().replace(Regex("""[^a-z0-9]"""), "")
    if (s.isEmpty()) return ""
    // Common Indonesian orthographic / speech-to-text variants
    s = s.replace("ch", "c")
      .replace("dj", "j")
      .replace("oe", "u")
      .replace("sy", "s")
      .replace("sh", "s")
      .replace("kh", "k")
      .replace("ph", "f")
      .replace("dh", "d")
      .replace("th", "t")
      .replace('y', 'i')
      .replace('z', 's')
      .replace('q', 'k')
      .replace('v', 'f')
    // Collapse consecutive duplicate letters (e.g. "annisa" -> "anisa", "muhammad" -> "muhamad")
    val sb = StringBuilder(s.length)
    for (ch in s) {
      if (sb.isEmpty() || sb.last() != ch) sb.append(ch)
    }
    return sb.toString()
  }

  private fun levenshtein(a: String, b: String): Int {
    if (a == b) return 0
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length
    var prev = IntArray(b.length + 1) { it }
    var curr = IntArray(b.length + 1)
    for (i in 1..a.length) {
      curr[0] = i
      for (j in 1..b.length) {
        val cost = if (a[i - 1] == b[j - 1]) 0 else 1
        curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
      }
      val tmp = prev
      prev = curr
      curr = tmp
    }
    return prev[b.length]
  }
}

object GeminiOrderExtractor {
  private const val MODEL = "gemini-3.5-flash-lite"

  suspend fun extractOrdersFromAudio(
    audioFile: File,
    knownPersonNames: List<String>,
    apiKey: String,
  ): Result<ExtractedAudioOrders> =
    extractOrdersFromAudio(
      audioFile = audioFile,
      knownPersonNames = knownPersonNames,
      aiConfig = AiConfig(provider = AiProvider.GEMINI, geminiApiKey = apiKey),
    )

  suspend fun extractOrdersFromAudio(
    audioFile: File,
    knownPersonNames: List<String>,
    aiConfig: AiConfig,
    onQuotaUpdated: ((CloudAiQuota) -> Unit)? = null,
  ): Result<ExtractedAudioOrders> =
    withContext(Dispatchers.IO) {
      runCatching {
        if (!audioFile.exists() || audioFile.length() == 0L) {
          error("File rekaman audio kosong")
        }
        val base64Audio = Base64.encodeToString(audioFile.readBytes(), Base64.NO_WRAP)

        if (aiConfig.provider == AiProvider.CLOUD) {
          val audioFormat = audioFile.extension.lowercase().ifBlank { "m4a" }
          val cloudResp =
            BagiRataBackendClient.extractAudioProxy(
              baseUrl = aiConfig.effectiveBackendUrl,
              token = aiConfig.cloudAuthToken,
              audioBase64 = base64Audio,
              format = audioFormat,
              knownPersonNames = knownPersonNames,
            )
          cloudResp.quota?.let { onQuotaUpdated?.invoke(it) }
          return@runCatching parseOrderJson(cloudResp.rawJson)
        }

        val knownNamesSection =
          if (knownPersonNames.isNotEmpty()) {
            "Daftar peserta yang SUDAH terdaftar di sesi ini: ${knownPersonNames.joinToString(", ")}. " +
              "Jika nama yang diucapkan terdengar mirip/ejaan lain dari salah satu nama di daftar (misal panggilan nama depan atau ejaan i/y), gunakan nama PERSIS dari daftar. " +
              "Jika yang disebut jelas nama orang lain yang belum ada di daftar, tuliskan nama orang tersebut persis sesuai yang terdengar di audio."
          } else {
            "Belum ada peserta terdaftar. Tuliskan nama setiap orang PERSIS seperti yang terdengar di audio (tanpa panggilan Mas/Mbak/Kak/Pak/Bu)."
          }

        val prompt =
          """
          Kamu adalah asisten pencatat pesanan makan bareng di restoran Indonesia.
          Dengarkan rekaman audio ini dengan teliti, transkripsikan secara akurat kata demi kata ke `transcript`, lalu ekstrak setiap pesanan makanan/minuman beserta nama pemesannya ke `orders`.
          $knownNamesSection

          ATURAN WAJIB (SANGAT PENTING):
          1. DILARANG KERAS mengarang, menebak, atau memakai nama contoh fiktif jika tidak benar-benar diucapkan di audio.
          2. Jika audio tidak menyebutkan nama pemesan untuk suatu menu, isi `person_names` dengan array kosong `[]`.
          3. Hapus kata sapaan (Mas, Mbak, Kak, Pak, Bu, Si) dari `person_names` — simpan hanya nama orangnya.
          4. Jika 1 menu dipesan patungan/sharing oleh beberapa orang, set `is_shared = true` dan masukkan semua nama pemesannya ke `person_names`.
          5. Jika seseorang memesan lebih dari 1 porsi untuk dirinya sendiri, set `quantity` sesuai jumlahnya dan `is_shared = false`.
          6. Jika beberapa orang masing-masing memesan menu yang sama (bukan sharing), buat entri terpisah untuk tiap orang.
          """.trimIndent()

        if (aiConfig.provider == AiProvider.OPENROUTER) {
          val openRouterPrompt =
            """
            $prompt

            Kembalikan HANYA objek JSON valid dengan format persis berikut (tanpa markdown/teks lain):
            {"transcript": "transkrip lengkap", "orders": [{"item_name": "nama menu", "quantity": 1, "person_names": ["nama orang"], "is_shared": false}]}
            """.trimIndent()

          val audioFormat = audioFile.extension.lowercase().ifBlank { "m4a" }
          val contentParts =
            JSONArray()
              .put(JSONObject().put("type", "text").put("text", openRouterPrompt))
              .put(
                JSONObject()
                  .put("type", "input_audio")
                  .put(
                    "input_audio",
                    JSONObject()
                      .put("data", base64Audio)
                      .put("format", audioFormat),
                  )
              )

          val jsonText =
            OpenRouterClient.requestMultimodalJson(
              apiKey = aiConfig.openRouterApiKey,
              model = aiConfig.effectiveOpenRouterModel,
              contentParts = contentParts,
              temperature = 0.0,
              readTimeoutMs = 45_000,
            )
          return@runCatching parseOrderJson(jsonText)
        }

        val apiKey = aiConfig.geminiApiKey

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
    return parseOrderJson(jsonText)
  }

  internal fun parseOrderJson(jsonText: String): ExtractedAudioOrders {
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
        val cleaned = PersonNameMatcher.cleanSpokenName(namesArr.optString(j, ""))
        if (cleaned.isNotBlank() && names.none { it.equals(cleaned, ignoreCase = true) }) {
          names.add(cleaned)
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
 * Rule-based Indonesian speech transcript parser for offline SpeechRecognizer mode.
 * Properly handles BOTH punctuated text AND continuous unpunctuated SpeechRecognizer output, e.g.:
 * - "Rizki pesan nasi goreng 1 sama es teh dua Ani pesan ayam bakar"
 * - "Nasi goreng buat Dika es teh punya Sinta"
 * - "Pizza margherita sharing buat Budi dan Ani"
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

  private val orderVerbPattern = """(?:pesan|pesen|order|mau|beli|ambil|makan|minum)"""
  private val orderVerbRegex = Regex("""\b$orderVerbPattern\b""", RegexOption.IGNORE_CASE)
  private val sharedKeywordRegex = Regex("""\b(?:sharing|patungan|bareng|barengan|berdua|bertiga|berempat|semua)\b""", RegexOption.IGNORE_CASE)
  private val leadingQtyRegex = Regex("""^(\d{1,2})\s*(?:x|porsi|gelas|botol|buah|pcs)?\s+(.+)$""", RegexOption.IGNORE_CASE)
  private val trailingQtyRegex = Regex("""^(.+?)\s+(\d{1,2})\s*(?:x|porsi|gelas|botol|buah|pcs)?$""", RegexOption.IGNORE_CASE)

  // Matches "<Item> buat/untuk/punya <Person>"
  private val itemForPersonRegex =
    Regex("""^(.+?)\s+(?:buat|untuk|punya|punyanya)\s+(.+)$""", RegexOption.IGNORE_CASE)

  fun parse(transcript: String, knownPersonNames: List<String>): ExtractedAudioOrders {
    val cleanTranscript = transcript.trim()
    if (cleanTranscript.isBlank()) {
      return ExtractedAudioOrders(transcript = "", orders = emptyList())
    }

    val normalizedClauses = splitIntoClauses(cleanTranscript, knownPersonNames)

    val extracted = mutableListOf<ExtractedOrderEntry>()
    var activePersonNames: List<String> = emptyList()

    for (clause in normalizedClauses) {
      val isSharedClause = sharedKeywordRegex.containsMatchIn(clause)

      // 1. "<Menu> sharing/patungan buat/untuk <Names>"
      val sharingForMatch =
        Regex("""^(.+?)\s+(?:sharing|patungan|bareng(?:an)?)\s+(?:buat|untuk|oleh)?\s*(.+)$""", RegexOption.IGNORE_CASE)
          .find(clause)
      if (sharingForMatch != null) {
        val rawMenu = sharingForMatch.groupValues[1].trim()
        val rawWho = sharingForMatch.groupValues[2].trim()
        val people = resolveSpokenPeople(rawWho, knownPersonNames, allowAllKeyword = true)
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

      // 2. "<Person> pesan/pesen/mau/order <Items>"
      val verbMatch = orderVerbRegex.find(clause)
      if (verbMatch != null) {
        val beforeVerb = clause.substring(0, verbMatch.range.first).trim()
        val afterVerb = clause.substring(verbMatch.range.last + 1).trim()
        val people =
          if (beforeVerb.isNotBlank()) {
            resolveSpokenPeople(beforeVerb, knownPersonNames)
          } else {
            activePersonNames
          }
        if (people.isNotEmpty()) activePersonNames = people
        addItemsFromFragment(afterVerb, people, isSharedClause || people.size > 1, extracted)
        continue
      }

      // 3. "<Menu> buat/untuk/punya <Person>"
      val itemForMatch = itemForPersonRegex.find(clause)
      if (itemForMatch != null) {
        val rawMenu = itemForMatch.groupValues[1].trim()
        val rawWho = itemForMatch.groupValues[2].trim()
        val people = resolveSpokenPeople(rawWho, knownPersonNames, allowAllKeyword = true)
        if (people.isNotEmpty()) {
          activePersonNames = people
          addItemsFromFragment(rawMenu, people, isSharedClause || people.size > 1, extracted)
          continue
        }
      }

      // 4. Leading known person (full name, first/middle token, or phonetic equivalent) without verb
      val leadingMatch = matchLeadingKnownPerson(clause, knownPersonNames)
      if (leadingMatch != null) {
        val (matchedName, rest) = leadingMatch
        activePersonNames = listOf(matchedName)
        addItemsFromFragment(rest, activePersonNames, isSharedClause, extracted)
        continue
      }

      // 5. Fallback: treat clause as items for active person
      val mentioned = findMentionedKnownNames(clause, knownPersonNames)
      val targetPeople = if (mentioned.isNotEmpty()) mentioned else activePersonNames
      addItemsFromFragment(clause, targetPeople, isSharedClause || targetPeople.size > 1, extracted)
    }

    return ExtractedAudioOrders(transcript = cleanTranscript, orders = extracted)
  }

  private val subjectIntroWords =
    setOf(
      "mas", "mbak", "mba", "kak", "kakak", "bang", "abang", "pak", "bapak",
      "bu", "ibu", "om", "tante", "si", "bro", "sis", "ko", "koko", "ci", "cici",
      "untuk", "buat",
    )

  /**
   * Splits both punctuated and unpunctuated continuous speech into per-person clauses.
   * For example: "Oke untuk Mas Rizki pesan nasi goreng 1 Mbak Candra pesan ayam bakar"
   * -> ["Oke untuk Mas Rizki pesan nasi goreng 1", "Mbak Candra pesan ayam bakar"]
   */
  private fun splitIntoClauses(raw: String, knownPersonNames: List<String>): List<String> {
    // Step A: Split on explicit punctuation and Indonesian conjunctions separating people
    val primaryChunks =
      raw
        .split(Regex("""[,;.\n]+|\blalu\b|\bterus\b|\btrus\b|\bkemudian\b|\bhabis itu\b|\bkalau\b|\bkalo\b""", RegexOption.IGNORE_CASE))
        .map { it.trim() }
        .filter { it.isNotBlank() }

    val result = mutableListOf<String>()
    for (chunk in primaryChunks) {
      val verbSplits = splitByOrderVerbs(chunk, knownPersonNames)
      for (sub in verbSplits) {
        // Also split before a mid-sentence known participant name if not preceded by "dan"/"sama"/"buat"/"untuk"
        val further = splitBeforeMidSentenceKnownName(sub, knownPersonNames)
        result.addAll(further)
      }
    }
    return result
  }

  /**
   * When a single unpunctuated chunk contains 2+ order verbs ("pesan", "mau", "order", ...),
   * splits cleanly before the subject of each subsequent order verb while keeping leading
   * fillers/honorifics ("Oke untuk Mas Rizki pesan...") attached to the first clause.
   */
  private fun splitByOrderVerbs(chunk: String, knownPersonNames: List<String>): List<String> {
    val verbMatches = orderVerbRegex.findAll(chunk).toList()
    if (verbMatches.size <= 1) return listOf(chunk)

    val tokenRegex = Regex("""\S+""")
    val splitOffsets = mutableListOf(0)

    for (k in 1 until verbMatches.size) {
      val sliceStart = verbMatches[k - 1].range.last + 1
      val sliceEnd = verbMatches[k].range.first
      if (sliceEnd <= sliceStart) continue
      val slice = chunk.substring(sliceStart, sliceEnd)
      val tokens = tokenRegex.findAll(slice).toList()
      if (tokens.size < 2) continue

      var subjIdx = tokens.lastIndex
      while (subjIdx > 0) {
        val prevLower = tokens[subjIdx - 1].value.lowercase()
        if (prevLower in subjectIntroWords) {
          subjIdx--
        } else if (prevLower in setOf("dan", "sama") && subjIdx >= 2) {
          val candidateBeforeConj = tokens[subjIdx - 2].value
          val precededByIntro = subjIdx >= 3 && tokens[subjIdx - 3].value.lowercase() in subjectIntroWords
          val isKnownBeforeConj =
            knownPersonNames.isNotEmpty() &&
              candidateBeforeConj.length >= 3 &&
              PersonNameMatcher.findBestMatch(candidateBeforeConj, knownPersonNames) { it } != null
          if (precededByIntro || isKnownBeforeConj) {
            subjIdx -= 2
          } else {
            break
          }
        } else if (
          knownPersonNames.isNotEmpty() &&
            prevLower !in numberWords &&
            prevLower !in PersonNameMatcher.leadingFillers
        ) {
          val prevMatch =
            if (tokens[subjIdx - 1].value.length >= 3) {
              PersonNameMatcher.findBestMatch(tokens[subjIdx - 1].value, knownPersonNames) { it }
            } else {
              null
            }
          val currMatch =
            if (tokens[subjIdx].value.length >= 3) {
              PersonNameMatcher.findBestMatch(tokens[subjIdx].value, knownPersonNames) { it }
            } else {
              null
            }
          if (prevMatch != null && prevMatch == currMatch) {
            subjIdx--
          } else {
            break
          }
        } else {
          break
        }
      }

      if (subjIdx > 0) {
        val absoluteSplit = sliceStart + tokens[subjIdx].range.first
        if (absoluteSplit > splitOffsets.last()) {
          splitOffsets.add(absoluteSplit)
        }
      }
    }

    if (splitOffsets.size <= 1) return listOf(chunk)
    val pieces = mutableListOf<String>()
    for (idx in splitOffsets.indices) {
      val start = splitOffsets[idx]
      val end = if (idx + 1 < splitOffsets.size) splitOffsets[idx + 1] else chunk.length
      val piece = chunk.substring(start, end).trim()
      if (piece.isNotBlank()) pieces.add(piece)
    }
    return pieces
  }

  private fun splitBeforeMidSentenceKnownName(chunk: String, knownPersonNames: List<String>): List<String> {
    if (knownPersonNames.isEmpty()) return listOf(chunk)
    val words = chunk.split(Regex("""\s+"""))
    if (words.size < 4) return listOf(chunk)

    // Never split within or before the subject of an existing order verb in this clause
    val firstVerbWordIdx = words.indexOfFirst { orderVerbRegex.matches(it) }
    val minSplitWordIdx = if (firstVerbWordIdx >= 0) firstVerbWordIdx + 2 else 2

    val connectorWords = setOf("dan", "sama", "buat", "untuk", "punya", "oleh", "dengan", "bareng", "sharing", "patungan")
    val splitIndices = mutableListOf(0)

    for (i in minSplitWordIdx until words.size - 1) {
      val prevLower = words[i - 1].lowercase()
      if (prevLower in connectorWords) continue
      val w = words[i]
      if (w.length < 3 || w.lowercase() in numberWords || w.lowercase() in PersonNameMatcher.leadingFillers) continue
      val matched = PersonNameMatcher.findBestMatch(w, knownPersonNames) { it }
      if (matched != null) {
        // Include any honorific immediately preceding the known name on the new clause's side
        var splitPos = i
        while (splitPos > splitIndices.last() && words[splitPos - 1].lowercase() in subjectIntroWords) {
          splitPos--
        }
        val preceding = words.subList(splitIndices.last(), splitPos)
        val hasMenuContentBefore =
          preceding.size >= 2 &&
            preceding.any { tok ->
              val low = tok.lowercase()
              low !in PersonNameMatcher.leadingFillers && !orderVerbRegex.matches(low)
            }
        if (hasMenuContentBefore) {
          splitIndices.add(splitPos)
        }
      }
    }

    if (splitIndices.size <= 1) return listOf(chunk)
    val pieces = mutableListOf<String>()
    for (idx in splitIndices.indices) {
      val start = splitIndices[idx]
      val end = if (idx + 1 < splitIndices.size) splitIndices[idx + 1] else words.size
      val piece = words.subList(start, end).joinToString(" ").trim()
      if (piece.isNotBlank()) pieces.add(piece)
    }
    return pieces
  }

  private fun matchLeadingKnownPerson(clause: String, knownPersonNames: List<String>): Pair<String, String>? {
    if (knownPersonNames.isEmpty()) return null
    val words = clause.split(Regex("""\s+"""))
    if (words.size < 2) return null

    // Skip leading fillers/honorifics (e.g. "Oke untuk Mas Rizki nasi goreng 1")
    var startIdx = 0
    while (startIdx < words.size - 1 && words[startIdx].lowercase() in PersonNameMatcher.leadingFillers) {
      startIdx++
    }
    val remaining = words.drop(startIdx)
    if (remaining.size < 2) return null

    // Try 2-word prefix first ONLY when both words match the same known person (e.g. "Rizky Pristian ..."),
    // so we never swallow the first word of a menu item (e.g. "Rizki nasi goreng").
    if (remaining.size > 2) {
      val w0 = PersonNameMatcher.cleanSpokenName(remaining[0])
      val w1 = PersonNameMatcher.cleanSpokenName(remaining[1])
      if (w0.length >= 2 && w1.length >= 2) {
        val m0 = PersonNameMatcher.findBestMatch(w0, knownPersonNames) { it }
        val m1 = PersonNameMatcher.findBestMatch(w1, knownPersonNames) { it }
        if (m0 != null && m0 == m1) {
          val rest = remaining.drop(2).joinToString(" ").trim(' ', ':', '-')
          if (rest.isNotBlank()) return m0 to rest
        }
      }
    }

    // Then try 1-word prefix (e.g. "Rizki nasi goreng")
    val firstWord = PersonNameMatcher.cleanSpokenName(remaining[0])
    if (firstWord.length >= 2) {
      val matched = PersonNameMatcher.findBestMatch(firstWord, knownPersonNames) { it }
      if (matched != null) {
        val rest = remaining.drop(1).joinToString(" ").trim(' ', ':', '-')
        if (rest.isNotBlank()) return matched to rest
      }
    }
    return null
  }

  private fun resolveSpokenPeople(
    rawWho: String,
    knownPersonNames: List<String>,
    allowAllKeyword: Boolean = false,
  ): List<String> {
    if (allowAllKeyword && rawWho.contains("semua", ignoreCase = true) && knownPersonNames.isNotEmpty()) {
      return knownPersonNames
    }

    val rawParts =
      rawWho
        .split(Regex("""\bdan\b|\bsama\b|&|,""", RegexOption.IGNORE_CASE))
        .map { PersonNameMatcher.cleanSpokenName(it) }
        .filter { it.length >= 2 && it.any { ch -> ch.isLetter() } }

    val resolved = mutableListOf<String>()
    for (part in rawParts) {
      val matched = PersonNameMatcher.findBestMatch(part, knownPersonNames) { it }
      val finalName = matched ?: part
      if (resolved.none { it.equals(finalName, ignoreCase = true) }) {
        resolved.add(finalName)
      }
    }
    return resolved
  }

  private fun findMentionedKnownNames(text: String, knownNames: List<String>): List<String> {
    val words = text.split(Regex("""\s+"""))
    val found = mutableListOf<String>()
    for (w in words) {
      if (w.length < 3) continue
      val matched = PersonNameMatcher.findBestMatch(w, knownNames) { it }
      if (matched != null && found.none { it.equals(matched, ignoreCase = true) }) {
        found.add(matched)
      }
    }
    return found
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
    val text =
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

    val nonFillerExists =
      text
        .split(" ")
        .filter { it.isNotBlank() }
        .any { it.lowercase() !in PersonNameMatcher.leadingFillers }
    if (!nonFillerExists) return 1 to ""

    return 1 to capitalizeWords(text)
  }

  private fun capitalizeWords(text: String): String {
    return text.split(" ").filter { it.isNotBlank() }.joinToString(" ") { word ->
      word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
  }
}
