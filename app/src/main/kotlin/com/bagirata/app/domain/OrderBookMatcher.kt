package com.bagirata.app.domain

import com.bagirata.app.data.AiConfig
import com.bagirata.app.data.AiProvider
import com.bagirata.app.data.BagiRataBackendClient
import com.bagirata.app.data.CloudAiQuota
import com.bagirata.app.data.OpenRouterClient
import com.bagirata.app.model.AutoMatchResult
import com.bagirata.app.model.BillItem
import com.bagirata.app.model.BookedOrderItem
import com.bagirata.app.model.Person
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ItemAllocation(
  val personIds: Set<String>,
  val quantity: Int = 1,
  val isShared: Boolean = false,
)

/**
 * Matches pre-recorded Order Book items (from audio/manual booking) against scanned POS receipt items.
 * - Uses Gemini semantic matching when an API key is configured (handles POS abbreviations like "NSI GRG SPCL" <-> "nasi goreng").
 * - Falls back to offline Indonesian food token/synonym matching when offline or if Gemini fails.
 * - Automatically splits receipt rows when multiple people ordered unequal quantities (e.g. 3x Es Teh -> 2x Budi + 1x Ani)
 *   or when only part of a receipt row's quantity was booked (leaving an unassigned remainder row).
 */
object OrderBookMatcher {
  private const val MODEL = "gemini-3.5-flash-lite"

  suspend fun matchReceiptToOrderBook(
    billItems: List<BillItem>,
    bookedOrders: List<BookedOrderItem>,
    people: List<Person>,
    apiKey: String,
  ): AutoMatchResult =
    matchReceiptToOrderBook(
      billItems = billItems,
      bookedOrders = bookedOrders,
      people = people,
      aiConfig = AiConfig(provider = AiProvider.GEMINI, geminiApiKey = apiKey),
    )

  suspend fun matchReceiptToOrderBook(
    billItems: List<BillItem>,
    bookedOrders: List<BookedOrderItem>,
    people: List<Person>,
    aiConfig: AiConfig,
    onQuotaUpdated: ((CloudAiQuota) -> Unit)? = null,
  ): AutoMatchResult {
    if (billItems.isEmpty() || bookedOrders.isEmpty() || people.isEmpty()) {
      return AutoMatchResult(
        resolvedItems = billItems,
        matchedItemCount = 0,
        unmatchedItemCount = billItems.size,
        splitItemCount = 0,
        usedAi = false,
      )
    }

    if (aiConfig.isConfigured) {
      val aiResult =
        runCatching {
          matchWithAi(billItems, bookedOrders, people, aiConfig, onQuotaUpdated)
        }.getOrNull()
      if (aiResult != null) {
        return aiResult
      }
    }

    return matchOffline(billItems, bookedOrders, people)
  }

  private suspend fun matchWithAi(
    billItems: List<BillItem>,
    bookedOrders: List<BookedOrderItem>,
    people: List<Person>,
    aiConfig: AiConfig,
    onQuotaUpdated: ((CloudAiQuota) -> Unit)?,
  ): AutoMatchResult =
    withContext(Dispatchers.IO) {
      val peopleById = people.associateBy { it.id }

      val receiptJson =
        JSONArray().apply {
          billItems.forEachIndexed { idx, item ->
            put(
              JSONObject()
                .put("bill_index", idx)
                .put("name", item.name)
                .put("quantity", item.quantity)
                .put("total_price", item.totalPrice)
            )
          }
        }

      val bookedJson =
        JSONArray().apply {
          bookedOrders.forEach { order ->
            val personIdsArr = JSONArray()
            val personNamesArr = JSONArray()
            order.personIds.forEach { pid ->
              peopleById[pid]?.let { p ->
                personIdsArr.put(p.id)
                personNamesArr.put(p.name)
              }
            }
            put(
              JSONObject()
                .put("order_name", order.name)
                .put("quantity", order.quantity)
                .put("is_shared", order.isShared)
                .put("person_ids", personIdsArr)
                .put("person_names", personNamesArr)
            )
          }
        }

      val prompt =
        """
        Kamu adalah sistem pencocokan menu struk restoran Indonesia dengan catatan pesanan (Order Book) dari rekaman audio.
        Cocokkan setiap item di `receipt_items` (pakai `bill_index`) dengan pesanan di `booked_orders`.
        Nama di struk sering disingkat POS (mis. "NSI GRG SPCL" = "Nasi Goreng", "ICED TEA SWT" = "Es Teh Manis", "AYM BKR" = "Ayam Bakar").

        Aturan:
        - Untuk setiap `bill_index` yang cocok, kembalikan array `allocations`.
        - Setiap allocation memiliki `person_ids` (HARUS persis ID dari `booked_orders`), `quantity` (jumlah porsi untuk allocation ini), dan `is_shared` (true jika 1 item dipatungan bersama).
        - Contoh 1 (beda jumlah porsi): Struk `3x Es Teh Manis`, Order Book: Budi 2x Es Teh, Ani 1x Es Teh -> allocations: [{person_ids:["id_budi"], quantity:2, is_shared:false}, {person_ids:["id_ani"], quantity:1, is_shared:false}].
        - Contoh 2 (sharing): Struk `1x Pizza Margherita`, Order Book: Pizza sharing Budi & Ani -> allocations: [{person_ids:["id_budi","id_ani"], quantity:1, is_shared:true}].
        - Jika item struk tidak ada kecocokan yang masuk akal di `booked_orders`, jangan masukkan (atau beri allocations kosong).

        receipt_items:
        $receiptJson

        booked_orders:
        $bookedJson
        """.trimIndent()

      val validPersonIds = people.map { it.id }.toSet()

      if (aiConfig.provider == AiProvider.CLOUD) {
        val cloudResp =
          BagiRataBackendClient.matchOrdersProxy(
            baseUrl = aiConfig.effectiveBackendUrl,
            token = aiConfig.cloudAuthToken,
            receiptItems = receiptJson,
            bookedOrders = bookedJson,
          )
        cloudResp.quota?.let { onQuotaUpdated?.invoke(it) }
        val allocationsByIndex = parseMatchJson(cloudResp.rawJson, validPersonIds)
        return@withContext applyAllocationsToBillItems(billItems, allocationsByIndex, usedAi = true)
      }

      if (aiConfig.provider == AiProvider.OPENROUTER) {
        val openRouterPrompt =
          """
          $prompt

          Kembalikan HANYA objek JSON valid dengan format persis berikut (tanpa markdown/teks lain):
          {"matches": [{"bill_index": 0, "allocations": [{"person_ids": ["id_1"], "quantity": 1, "is_shared": false}]}]}
          """.trimIndent()
        val jsonText =
          OpenRouterClient.requestTextJson(
            apiKey = aiConfig.openRouterApiKey,
            model = aiConfig.effectiveOpenRouterModel,
            prompt = openRouterPrompt,
            temperature = 0.0,
            readTimeoutMs = 25_000,
          )
        val allocationsByIndex = parseMatchJson(jsonText, validPersonIds)
        return@withContext applyAllocationsToBillItems(billItems, allocationsByIndex, usedAi = true)
      }

      val apiKey = aiConfig.geminiApiKey
      val responseSchema =
        JSONObject().apply {
          put("type", "OBJECT")
          put(
            "properties",
            JSONObject().apply {
              put(
                "matches",
                JSONObject().apply {
                  put("type", "ARRAY")
                  put(
                    "items",
                    JSONObject().apply {
                      put("type", "OBJECT")
                      put(
                        "properties",
                        JSONObject().apply {
                          put("bill_index", JSONObject().put("type", "INTEGER"))
                          put(
                            "allocations",
                            JSONObject().apply {
                              put("type", "ARRAY")
                              put(
                                "items",
                                JSONObject().apply {
                                  put("type", "OBJECT")
                                  put(
                                    "properties",
                                    JSONObject().apply {
                                      put(
                                        "person_ids",
                                        JSONObject().apply {
                                          put("type", "ARRAY")
                                          put("items", JSONObject().put("type", "STRING"))
                                        },
                                      )
                                      put("quantity", JSONObject().put("type", "INTEGER"))
                                      put("is_shared", JSONObject().put("type", "BOOLEAN"))
                                    },
                                  )
                                  put("required", JSONArray(listOf("person_ids", "quantity", "is_shared")))
                                },
                              )
                            },
                          )
                        },
                      )
                      put("required", JSONArray(listOf("bill_index", "allocations")))
                    },
                  )
                },
              )
            },
          )
          put("required", JSONArray(listOf("matches")))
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
        error("Gemini match HTTP $statusCode")
      }

      val allocationsByIndex = parseGeminiMatchResponse(responseText, validPersonIds)
      applyAllocationsToBillItems(billItems, allocationsByIndex, usedAi = true)
    }

  internal fun parseGeminiMatchResponse(
    responseText: String,
    validPersonIds: Set<String>,
  ): Map<Int, List<ItemAllocation>> {
    val root = JSONObject(responseText)
    val candidates = root.getJSONArray("candidates")
    val content = candidates.getJSONObject(0).getJSONObject("content")
    val parts = content.getJSONArray("parts")
    val jsonText = parts.getJSONObject(0).getString("text").trim()
    return parseMatchJson(jsonText, validPersonIds)
  }

  internal fun parseMatchJson(
    jsonText: String,
    validPersonIds: Set<String>,
  ): Map<Int, List<ItemAllocation>> {
    val data = JSONObject(jsonText)
    val matchesArr = data.optJSONArray("matches") ?: JSONArray()
    val result = mutableMapOf<Int, MutableList<ItemAllocation>>()

    for (i in 0 until matchesArr.length()) {
      val matchObj = matchesArr.getJSONObject(i)
      val billIndex = matchObj.optInt("bill_index", -1)
      if (billIndex < 0) continue

      val allocsArr = matchObj.optJSONArray("allocations") ?: JSONArray()
      val allocs = mutableListOf<ItemAllocation>()
      for (j in 0 until allocsArr.length()) {
        val allocObj = allocsArr.getJSONObject(j)
        val pIdsArr = allocObj.optJSONArray("person_ids") ?: JSONArray()
        val pIds = mutableSetOf<String>()
        for (k in 0 until pIdsArr.length()) {
          val pid = pIdsArr.optString(k, "").trim()
          if (pid in validPersonIds) pIds.add(pid)
        }
        if (pIds.isEmpty()) continue
        val qty = allocObj.optInt("quantity", 1).coerceAtLeast(1)
        val isShared = allocObj.optBoolean("is_shared", pIds.size > 1)
        allocs.add(ItemAllocation(personIds = pIds, quantity = qty, isShared = isShared))
      }

      if (allocs.isNotEmpty()) {
        result.getOrPut(billIndex) { mutableListOf() }.addAll(allocs)
      }
    }
    return result
  }

  /**
   * Offline fuzzy Indonesian food matcher used when no Gemini API key is configured or offline.
   */
  fun matchOffline(
    billItems: List<BillItem>,
    bookedOrders: List<BookedOrderItem>,
    people: List<Person>,
  ): AutoMatchResult {
    val validPersonIds = people.map { it.id }.toSet()
    val allocationsByIndex = mutableMapOf<Int, MutableList<ItemAllocation>>()

    for (order in bookedOrders) {
      val validOrderPeople = order.personIds.filter { it in validPersonIds }.toSet()
      if (validOrderPeople.isEmpty()) continue

      var bestBillIdx = -1
      var bestScore = 0.0
      for (idx in billItems.indices) {
        val score = menuSimilarityScore(order.name, billItems[idx].name)
        if (score > bestScore) {
          bestScore = score
          bestBillIdx = idx
        }
      }

      if (bestBillIdx >= 0 && bestScore >= 0.42) {
        allocationsByIndex
          .getOrPut(bestBillIdx) { mutableListOf() }
          .add(
            ItemAllocation(
              personIds = validOrderPeople,
              quantity = order.quantity.coerceAtLeast(1),
              isShared = order.isShared || validOrderPeople.size > 1,
            )
          )
      }
    }

    return applyAllocationsToBillItems(billItems, allocationsByIndex, usedAi = false)
  }

  /**
   * Applies matched allocations to receipt items:
   * - Shared items stay as a single row assigned to all sharing participants.
   * - Equal 1-each allocations covering the full receipt quantity stay as a single row.
   * - Unequal quantities (e.g. 3x Es Teh -> 2x Budi + 1x Ani) or partial coverage (2 of 3 booked)
   *   automatically split into cleanly priced sub-rows preserving the exact original totalPrice.
   */
  internal fun applyAllocationsToBillItems(
    billItems: List<BillItem>,
    allocationsByIndex: Map<Int, List<ItemAllocation>>,
    usedAi: Boolean,
  ): AutoMatchResult {
    val resolved = mutableListOf<BillItem>()
    var matchedCount = 0
    var unmatchedCount = 0
    var splitCount = 0

    billItems.forEachIndexed { idx, item ->
      val rawAllocs = allocationsByIndex[idx].orEmpty().filter { it.personIds.isNotEmpty() }
      if (rawAllocs.isEmpty()) {
        resolved.add(item)
        unmatchedCount++
        return@forEachIndexed
      }

      // Merge duplicate single-person allocations for the same receipt row (e.g. Budi ordered 1 + later ordered 1 more)
      val mergedAllocs = mergeSameAssigneeAllocations(rawAllocs)

      // Single allocation covering the whole item (either 1 person or shared item)
      val totalAllocatedQty = mergedAllocs.sumOf { it.quantity }
      val allShared = mergedAllocs.size == 1 && mergedAllocs[0].isShared
      val allSingleEqualFullCoverage =
        mergedAllocs.all { !it.isShared && it.personIds.size == 1 && it.quantity == 1 } &&
          totalAllocatedQty == item.quantity

      if (allShared || (mergedAllocs.size == 1 && (totalAllocatedQty >= item.quantity || item.quantity == 1))) {
        val allPeople = mergedAllocs.flatMap { it.personIds }.toSet()
        resolved.add(item.copy(assignedPersonIds = allPeople, autoMappedFromAudio = true))
        matchedCount++
        return@forEachIndexed
      }

      if (allSingleEqualFullCoverage) {
        val allPeople = mergedAllocs.flatMap { it.personIds }.toSet()
        resolved.add(item.copy(assignedPersonIds = allPeople, autoMappedFromAudio = true))
        matchedCount++
        return@forEachIndexed
      }

      // Need to split row proportionally by quantity (and add unassigned remainder if booked qty < receipt qty)
      val effectiveTotalQty = max(item.quantity, totalAllocatedQty)
      val slices = mutableListOf<Pair<Int, Set<String>>>()
      for (alloc in mergedAllocs) {
        slices.add(alloc.quantity to alloc.personIds)
      }
      val remainderQty = item.quantity - totalAllocatedQty
      if (remainderQty > 0) {
        slices.add(remainderQty to emptySet())
      }

      if (slices.size <= 1) {
        val allPeople = mergedAllocs.flatMap { it.personIds }.toSet()
        resolved.add(item.copy(assignedPersonIds = allPeople, autoMappedFromAudio = true))
        matchedCount++
      } else {
        splitCount++
        var remainingPrice = item.totalPrice
        slices.forEachIndexed { sliceIdx, (sliceQty, assignees) ->
          val slicePrice =
            if (sliceIdx == slices.lastIndex) {
              remainingPrice.coerceAtLeast(0L)
            } else {
              ((item.totalPrice.toDouble() * sliceQty.toDouble()) / effectiveTotalQty.toDouble())
                .roundToLong()
                .coerceAtMost(remainingPrice)
            }
          remainingPrice -= slicePrice

          val isMappedSlice = assignees.isNotEmpty()
          if (isMappedSlice) matchedCount++ else unmatchedCount++

          resolved.add(
            BillItem(
              id = if (sliceIdx == 0) item.id else UUID.randomUUID().toString(),
              name = item.name,
              quantity = sliceQty,
              totalPrice = slicePrice,
              assignedPersonIds = assignees,
              autoMappedFromAudio = isMappedSlice,
            )
          )
        }
      }
    }

    return AutoMatchResult(
      resolvedItems = resolved,
      matchedItemCount = matchedCount,
      unmatchedItemCount = unmatchedCount,
      splitItemCount = splitCount,
      usedAi = usedAi,
    )
  }

  private fun mergeSameAssigneeAllocations(allocs: List<ItemAllocation>): List<ItemAllocation> {
    val result = mutableListOf<ItemAllocation>()
    for (alloc in allocs) {
      val existingIdx =
        result.indexOfFirst { it.personIds == alloc.personIds && it.isShared == alloc.isShared }
      if (existingIdx >= 0) {
        val existing = result[existingIdx]
        result[existingIdx] = existing.copy(quantity = existing.quantity + alloc.quantity)
      } else {
        result.add(alloc)
      }
    }
    return result
  }

  private val indonesianSynonyms =
    mapOf(
      "nasgor" to "nasi goreng",
      "migor" to "mie goreng",
      "miegor" to "mie goreng",
      "esteh" to "es teh",
      "iced" to "es",
      "ice" to "es",
      "tea" to "teh",
      "sweet" to "manis",
      "swt" to "manis",
      "nsi" to "nasi",
      "grg" to "goreng",
      "spcl" to "spesial",
      "aym" to "ayam",
      "bkr" to "bakar",
      "mdu" to "madu",
      "kmb" to "kambing",
      "kmbg" to "kambing",
      "satay" to "sate",
      "orange" to "jeruk",
      "jrk" to "jeruk",
      "coffee" to "kopi",
      "kopsus" to "kopi susu",
      "mineral" to "air mineral",
      "aqua" to "air mineral",
      "leminerale" to "air mineral",
      "lrg" to "large",
      "sharing" to "",
      "patungan" to "",
    )

  internal fun menuSimilarityScore(a: String, b: String): Double {
    val tokensA = normalizeMenuTokens(a)
    val tokensB = normalizeMenuTokens(b)
    if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0

    val joinedA = tokensA.joinToString(" ")
    val joinedB = tokensB.joinToString(" ")
    if (joinedA == joinedB) return 1.0
    if (joinedA.contains(joinedB) || joinedB.contains(joinedA)) return 0.85

    var matched = 0.0
    for (ta in tokensA) {
      val bestTokenMatch =
        tokensB.maxOf { tb ->
          when {
            ta == tb -> 1.0
            ta.length >= 3 && tb.length >= 3 && (ta.startsWith(tb) || tb.startsWith(ta)) -> 0.85
            isConsonantAbbreviation(ta, tb) || isConsonantAbbreviation(tb, ta) -> 0.8
            else -> 0.0
          }
        }
      matched += bestTokenMatch
    }

    val recallA = matched / tokensA.size.toDouble()
    val unionSize = (tokensA + tokensB).toSet().size.toDouble()
    val jaccard = matched / unionSize.coerceAtLeast(1.0)
    return (recallA * 0.65) + (jaccard * 0.35)
  }

  private fun normalizeMenuTokens(raw: String): List<String> {
    return raw
      .lowercase()
      .replace(Regex("""[^a-z0-9\s]"""), " ")
      .split(Regex("""\s+"""))
      .filter { it.isNotBlank() }
      .flatMap { token ->
        val mapped = indonesianSynonyms[token] ?: token
        mapped.split(" ").filter { it.isNotBlank() }
      }
  }

  /**
   * Checks if `short` is a consonant-skeleton POS abbreviation of `full` (e.g. "nsi" -> "nasi", "grg" -> "goreng").
   */
  private fun isConsonantAbbreviation(short: String, full: String): Boolean {
    if (short.length < 3 || short.length >= full.length) return false
    var i = 0
    for (ch in full) {
      if (i < short.length && ch == short[i]) i++
    }
    return i == short.length
  }
}
