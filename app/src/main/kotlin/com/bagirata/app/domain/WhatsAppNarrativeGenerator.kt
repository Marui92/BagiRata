package com.bagirata.app.domain

import com.bagirata.app.data.AiConfig
import com.bagirata.app.data.AiProvider
import com.bagirata.app.data.BagiRataBackendClient
import com.bagirata.app.data.CloudAiQuota
import com.bagirata.app.data.OpenRouterClient
import com.bagirata.app.model.PersonBillSummary
import com.bagirata.app.model.PersonNarrative
import com.bagirata.app.model.WhatsAppNarrativeMode
import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Generates short, personalized Indonesian narratives (health tips, calorie estimates, or fun notes)
 * per person based on their ordered items.
 * - Uses a single batched Gemini API call when an API key is configured.
 * - Falls back seamlessly to a menu-aware Indonesian offline generator when offline or if Gemini fails.
 */
object WhatsAppNarrativeGenerator {
  private const val MODEL = "gemini-3.5-flash-lite"

  private val concreteModes =
    listOf(
      WhatsAppNarrativeMode.HEALTH,
      WhatsAppNarrativeMode.CALORIES,
      WhatsAppNarrativeMode.FUN,
    )

  suspend fun generateNarratives(
    summaries: List<PersonBillSummary>,
    billTitle: String,
    mode: WhatsAppNarrativeMode,
    apiKey: String,
    random: Random = Random.Default,
  ): Map<String, PersonNarrative> =
    generateNarratives(
      summaries = summaries,
      billTitle = billTitle,
      mode = mode,
      aiConfig = AiConfig(provider = AiProvider.GEMINI, geminiApiKey = apiKey),
      random = random,
    )

  suspend fun generateNarratives(
    summaries: List<PersonBillSummary>,
    billTitle: String,
    mode: WhatsAppNarrativeMode,
    aiConfig: AiConfig,
    random: Random = Random.Default,
    onQuotaUpdated: ((CloudAiQuota) -> Unit)? = null,
  ): Map<String, PersonNarrative> {
    if (mode == WhatsAppNarrativeMode.OFF || summaries.isEmpty()) return emptyMap()

    val styleByPersonId = assignConcreteStyles(summaries, mode, random)

    if (aiConfig.isConfigured) {
      val aiNotes =
        runCatching {
          generateWithAi(summaries, billTitle, styleByPersonId, aiConfig, onQuotaUpdated)
        }.getOrNull()
      if (!aiNotes.isNullOrEmpty()) {
        // Fill any missing person with offline fallback so nobody is left blank
        val offlineFallback = generateOfflineNarratives(summaries, styleByPersonId, random)
        return summaries.associate { summary ->
          val pid = summary.person.id
          pid to (aiNotes[pid] ?: offlineFallback.getValue(pid))
        }
      }
    }

    return generateOfflineNarratives(summaries, styleByPersonId, random)
  }

  internal fun assignConcreteStyles(
    summaries: List<PersonBillSummary>,
    mode: WhatsAppNarrativeMode,
    random: Random = Random.Default,
  ): Map<String, WhatsAppNarrativeMode> {
    if (mode != WhatsAppNarrativeMode.RANDOM) {
      return summaries.associate { it.person.id to mode }
    }
    val shuffledPool = concreteModes.shuffled(random)
    return summaries.mapIndexed { idx, summary ->
      val chosen =
        if (idx < shuffledPool.size) {
          shuffledPool[idx]
        } else {
          concreteModes[random.nextInt(concreteModes.size)]
        }
      summary.person.id to chosen
    }.toMap()
  }

  private suspend fun generateWithAi(
    summaries: List<PersonBillSummary>,
    billTitle: String,
    styleByPersonId: Map<String, WhatsAppNarrativeMode>,
    aiConfig: AiConfig,
    onQuotaUpdated: ((CloudAiQuota) -> Unit)?,
  ): Map<String, PersonNarrative> =
    withContext(Dispatchers.IO) {
      val peopleJson =
        JSONArray().apply {
          summaries.forEach { s ->
            val style = styleByPersonId[s.person.id] ?: WhatsAppNarrativeMode.HEALTH
            val itemsDesc =
              if (s.items.isEmpty()) {
                "(belum ada item)"
              } else {
                s.items.joinToString(", ") { share ->
                  val shareNote = if (share.splitCount > 1) " (patungan 1/${share.splitCount})" else ""
                  "${share.item.quantity}x ${share.item.name}$shareNote"
                }
              }
            put(
              JSONObject()
                .put("person_id", s.person.id)
                .put("name", s.person.name)
                .put("style", style.name)
                .put("items", itemsDesc)
            )
          }
        }

      val prompt =
        """
        Kamu adalah asisten ramah di aplikasi split bill Indonesia bernama BagiRata.
        Buat catatan personal singkat (1 sampai 2 kalimat, maksimal 220 karakter) dalam Bahasa Indonesia santai untuk tiap orang berdasarkan menu yang mereka pesan di "${billTitle.ifBlank { "acara makan bareng" }}".

        Ikuti `style` masing-masing orang:
        - HEALTH: Beri tips kesehatan praktis & ramah sesuai menu (mis. imbangi air putih, tambah serat/sayur, jalan santai, atau kurangi gula jika minum manis). Jangan menghakimi.
        - CALORIES: Beri perkiraan kisaran kalori wajar (mis. ~550–700 kkal) berdasarkan menu & porsinya (perhatikan jika patungan 1/N maka porsinya dibagi), plus 1 saran aktivitas ringan/minum air.
        - FUN: Beri komentar ringan, hangat, dan lucu/roasting tipis yang akrab terkait pilihan menunya (tetap sopan & menyenangkan).

        Boleh pakai 1-2 emoji yang natural. Jangan ulangi harga atau total tagihan.

        Data peserta:
        $peopleJson
        """.trimIndent()

      if (aiConfig.provider == AiProvider.CLOUD) {
        val cloudResp =
          BagiRataBackendClient.generateNarrativesProxy(
            baseUrl = aiConfig.effectiveBackendUrl,
            token = aiConfig.cloudAuthToken,
            billTitle = billTitle,
            people = peopleJson,
          )
        cloudResp.quota?.let { onQuotaUpdated?.invoke(it) }
        return@withContext parseNarrativesJson(cloudResp.rawJson, styleByPersonId)
      }

      if (aiConfig.provider == AiProvider.OPENROUTER) {
        val openRouterPrompt =
          """
          $prompt

          Kembalikan HANYA objek JSON valid dengan format persis berikut (tanpa markdown/teks lain):
          {"notes": [{"person_id": "id_peserta", "note": "catatan personal singkat"}]}
          """.trimIndent()
        val jsonText =
          OpenRouterClient.requestTextJson(
            apiKey = aiConfig.openRouterApiKey,
            model = aiConfig.effectiveOpenRouterModel,
            prompt = openRouterPrompt,
            temperature = 0.7,
            readTimeoutMs = 25_000,
          )
        return@withContext parseNarrativesJson(jsonText, styleByPersonId)
      }

      val apiKey = aiConfig.geminiApiKey
      val responseSchema =
        JSONObject().apply {
          put("type", "OBJECT")
          put(
            "properties",
            JSONObject().apply {
              put(
                "notes",
                JSONObject().apply {
                  put("type", "ARRAY")
                  put(
                    "items",
                    JSONObject().apply {
                      put("type", "OBJECT")
                      put(
                        "properties",
                        JSONObject().apply {
                          put("person_id", JSONObject().put("type", "STRING"))
                          put("note", JSONObject().put("type", "STRING"))
                        },
                      )
                      put("required", JSONArray(listOf("person_id", "note")))
                    },
                  )
                },
              )
            },
          )
          put("required", JSONArray(listOf("notes")))
        }

      val requestBody =
        JSONObject().apply {
          put(
            "contents",
            JSONArray().put(
              JSONObject().put(
                "parts",
                JSONArray().put(JSONObject().put("text", prompt)),
              )
            ),
          )
          put(
            "generationConfig",
            JSONObject()
              .put("temperature", 0.7)
              .put("responseMimeType", "application/json")
              .put("responseSchema", responseSchema),
          )
        }

      val endpoint =
        URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent?key=$apiKey")
      val conn =
        (endpoint.openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          connectTimeout = 15_000
          readTimeout = 25_000
          doOutput = true
          setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }

      conn.outputStream.use { os ->
        os.write(requestBody.toString().toByteArray(Charsets.UTF_8))
      }

      val statusCode = conn.responseCode
      val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
      val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
      conn.disconnect()

      if (statusCode !in 200..299) {
        error("Gemini narrative HTTP $statusCode")
      }

      parseGeminiNarratives(responseText, styleByPersonId)
    }

  internal fun parseGeminiNarratives(
    responseText: String,
    styleByPersonId: Map<String, WhatsAppNarrativeMode>,
  ): Map<String, PersonNarrative> {
    val root = JSONObject(responseText)
    val candidates = root.getJSONArray("candidates")
    val content = candidates.getJSONObject(0).getJSONObject("content")
    val parts = content.getJSONArray("parts")
    val jsonText = parts.getJSONObject(0).getString("text").trim()
    return parseNarrativesJson(jsonText, styleByPersonId)
  }

  internal fun parseNarrativesJson(
    jsonText: String,
    styleByPersonId: Map<String, WhatsAppNarrativeMode>,
  ): Map<String, PersonNarrative> {
    val data = JSONObject(jsonText)
    val notesArr = data.optJSONArray("notes") ?: JSONArray()
    val result = mutableMapOf<String, PersonNarrative>()

    for (i in 0 until notesArr.length()) {
      val obj = notesArr.getJSONObject(i)
      val pid = obj.optString("person_id", "").trim()
      val note = obj.optString("note", "").trim()
      if (pid.isNotBlank() && note.isNotBlank()) {
        val style = styleByPersonId[pid] ?: WhatsAppNarrativeMode.HEALTH
        result[pid] = PersonNarrative(styleLabel = "${style.emoji} ${style.label}", text = note, usedAi = true)
      }
    }
    return result
  }

  internal fun generateOfflineNarratives(
    summaries: List<PersonBillSummary>,
    styleByPersonId: Map<String, WhatsAppNarrativeMode>,
    random: Random = Random.Default,
  ): Map<String, PersonNarrative> {
    return summaries.associate { summary ->
      val style = styleByPersonId[summary.person.id] ?: WhatsAppNarrativeMode.HEALTH
      val text = buildOfflineNoteForPerson(summary, style, random)
      summary.person.id to PersonNarrative(styleLabel = "${style.emoji} ${style.label}", text = text, usedAi = false)
    }
  }

  private fun buildOfflineNoteForPerson(
    summary: PersonBillSummary,
    style: WhatsAppNarrativeMode,
    random: Random,
  ): String {
    if (summary.items.isEmpty()) {
      return "Belum ada pesanan tercatat, jangan lupa tetap makan teratur dan cukup minum air putih ya! 💧"
    }

    val allMenuText = summary.items.joinToString(" ") { it.item.name.lowercase() }
    val hasSweetDrink =
      listOf("es teh", "manis", "kopi susu", "gula aren", "boba", "thai tea", "es jeruk", "soda", "coklat", "cake", "es krim")
        .any { allMenuText.contains(it) }
    val hasRichOrFried =
      listOf("kambing", "sate", "tengkleng", "thengkleng", "goreng", "gulai", "rendang", "pizza", "burger", "bebek", "kulit", "kerupuk", "keju")
        .any { allMenuText.contains(it) }
    val hasSpicy =
      listOf("rica", "pedas", "sambal", "geprek", "seblak", "balado", "mercon").any { allMenuText.contains(it) }
    val hasCoffee = listOf("kopi", "coffee", "latte", "espresso", "americano", "kopsus").any { allMenuText.contains(it) }
    val hasLight = listOf("air mineral", "teh tawar", "salad", "sayur", "sop", "sup", "buah").any { allMenuText.contains(it) }
    val hasSharing = summary.items.any { it.splitCount > 1 }

    return when (style) {
      WhatsAppNarrativeMode.HEALTH -> {
        when {
          hasRichOrFried && hasSweetDrink ->
            "Kombinasi menu gurih dan minuman manis kali ini cukup mantap—imbangi dengan air putih ekstra dan jalan santai 10–15 menit setelah makan ya! 💧🚶"
          hasSpicy ->
            "Menu pedasnya menggugah selera! Jangan lupa minum air putih yang cukup supaya lambung tetap nyaman setelah makan 🌶️💧"
          hasRichOrFried ->
            "Lauk gurih/berlemak hari ini enak banget, nanti di jam makan berikutnya coba tambah buah atau sayur berserat ya biar pencernaan tetap seimbang 🥗✨"
          hasSweetDrink && hasCoffee ->
            "Asupan kafein dan gula dari minuman hari ini lumayan terasa—imbangi dengan 2 gelas air putih biar tubuh tetap terhidrasi ☕💧"
          hasSweetDrink ->
            "Minuman manisnya bikin segar! Jangan lupa imbangi dengan air mineral yang cukup di sisa hari ini ya 💧"
          hasLight ->
            "Pilihan menu yang ringan dan seimbang! Pertahankan pola makan begini biar energi tetap stabil seharian 🌿✨"
          else ->
            "Semoga makannya nikmat dan bikin makin bertenaga! Jangan lupa cukup minum air putih dan sempatkan peregangan ringan ya 💧😊"
        }
      }

      WhatsAppNarrativeMode.CALORIES -> {
        val estKcal = estimateCalories(summary)
        val low = ((estKcal * 0.85) / 50).toInt() * 50
        val high = (((estKcal * 1.15) / 50).toInt() * 50).coerceAtLeast(low + 100)
        val walkMinutes = (estKcal / 35).coerceIn(10, 45)
        "Perkiraan porsi pesananmu sekitar ~$low–$high kkal 🔥 Imbangi dengan minum air putih dan jalan santai ~$walkMinutes menit biar tetap bugar!"
      }

      WhatsAppNarrativeMode.FUN -> {
        val options =
          buildList {
            if (hasRichOrFried && hasSweetDrink) {
              add("Menu gurih plus yang manis-manis—definisi healing perut yang hakiki! Besok olahraga dikit ya biar impas 😄🔥")
            }
            if (hasSharing) {
              add("Tim solid banget nih sampai ada menu patungan! Makan bareng memang paling nikmat apalagi kalau bayarnya juga bagi rata 🤝😄")
            }
            if (hasCoffee) {
              add("Pesanan lengkap dengan amunisi kopi—siap lanjut produktif (atau lanjut nongkrong lagi) nih! ☕⚡")
            }
            if (hasSpicy) {
              add("Tim pecinta pedas hadir! Semoga lidah senang, perut aman, dan dompet tetap tenang 🌶️😄")
            }
            if (summary.items.size >= 3) {
              add("List pesanannya paling lengkap nih, jelas paling puas makannya! Jangan lupa minum air putih ya habis pesta kuliner 🍽️✨")
            }
            add("Selera makanmu mantap banget hari ini! Yang penting perut kenyang, hati senang, dan patungan langsung lunas 😄🙌")
          }
        options[random.nextInt(options.size)]
      }

      WhatsAppNarrativeMode.RANDOM, WhatsAppNarrativeMode.OFF ->
        "Semoga makanannya nikmat dan jangan lupa minum air putih yang cukup ya! 💧"
    }
  }

  internal fun estimateCalories(summary: PersonBillSummary): Int {
    var total = 0.0
    for (share in summary.items) {
      val name = share.item.name.lowercase()
      val unitKcal =
        when {
          listOf("nasi goreng", "mie goreng", "kwetiau", "bihun").any { name.contains(it) } -> 580.0
          listOf("pizza").any { name.contains(it) } -> 900.0
          listOf("sate", "tengkleng", "thengkleng", "gulai", "rendang", "bebek").any { name.contains(it) } -> 520.0
          listOf("ayam", "ikan", "daging", "steak", "burger").any { name.contains(it) } -> 420.0
          listOf("nasi putih", "nasi").any { name.contains(it) } -> 210.0
          listOf("kopi susu", "boba", "thai tea", "milkshake", "coklat").any { name.contains(it) } -> 230.0
          listOf("es teh", "es jeruk", "manis", "soda").any { name.contains(it) } -> 120.0
          listOf("air mineral", "teh tawar", "americano").any { name.contains(it) } -> 10.0
          listOf("kerupuk", "kentang", "gorengan", "snack").any { name.contains(it) } -> 160.0
          else -> 320.0
        }
      val effectiveQty = share.item.quantity.coerceAtLeast(1)
      total += (unitKcal * effectiveQty) / share.splitCount.coerceAtLeast(1)
    }
    return total.toInt().coerceAtLeast(100)
  }
}
