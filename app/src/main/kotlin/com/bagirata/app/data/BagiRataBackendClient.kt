package com.bagirata.app.data

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class AuthResponse(
  val token: String,
  val user: AuthUser,
  val quota: CloudAiQuota?,
)

data class SyncPullResponse(
  val payload: JSONObject?,
  val updatedAt: String?,
)

data class CloudJsonResponse(
  val rawJson: String,
  val quota: CloudAiQuota?,
)

class QuotaExceededException(
  message: String,
  val quota: CloudAiQuota? = null,
) : Exception(message)

data class SubscriptionPlanItem(
  val code: String,
  val name: String,
  val priceIdr: Long,
  val durationDays: Int,
  val dailyAiLimit: Int,
  val badge: String,
  val features: List<String>,
)

data class SubscriptionOverview(
  val user: AuthUser,
  val quota: CloudAiQuota?,
  val canClaimTrial: Boolean,
  val trialDays: Int,
  val plans: List<SubscriptionPlanItem>,
  val pendingReferenceCode: String? = null,
  val activePlanCode: String? = null,
  val activeExpiresAt: String? = null,
)

data class SubscriptionActionResult(
  val overview: SubscriptionOverview,
  val message: String,
  val activated: Boolean,
  val referenceCode: String? = null,
)

data class SharedBillLinkResult(
  val code: String,
  val url: String,
)

/**
 * HTTP client for the BagiRata Vercel + Neon Postgres backend:
 * - Auth (Register, Login, Google Sign-In, /me)
 * - Cloud Sync (GET/PUT /api/sync)
 * - Quota-managed AI Proxy (/api/ai/scan-receipt, extract-audio, match-orders, narratives)
 */
object BagiRataBackendClient {

  suspend fun register(
    baseUrl: String,
    name: String,
    email: String,
    password: String,
  ): Result<AuthResponse> =
    withContext(Dispatchers.IO) {
      runCatching {
        val body =
          JSONObject()
            .put("name", name.trim())
            .put("email", email.trim())
            .put("password", password)
        val json = requestJson(baseUrl, "/api/auth/register", "POST", body = body)
        parseAuthResponse(json)
      }
    }

  suspend fun login(
    baseUrl: String,
    email: String,
    password: String,
  ): Result<AuthResponse> =
    withContext(Dispatchers.IO) {
      runCatching {
        val body =
          JSONObject()
            .put("email", email.trim())
            .put("password", password)
        val json = requestJson(baseUrl, "/api/auth/login", "POST", body = body)
        parseAuthResponse(json)
      }
    }

  suspend fun loginWithGoogle(
    baseUrl: String,
    idToken: String,
  ): Result<AuthResponse> =
    withContext(Dispatchers.IO) {
      runCatching {
        val body = JSONObject().put("idToken", idToken.trim())
        val json = requestJson(baseUrl, "/api/auth/google", "POST", body = body)
        parseAuthResponse(json)
      }
    }

  suspend fun fetchMe(
    baseUrl: String,
    token: String,
  ): Result<Pair<AuthUser, CloudAiQuota?>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val json = requestJson(baseUrl, "/api/auth/me", "GET", token = token)
        val user =
          AuthStore.parseUserJson(json.getJSONObject("user").toString())
            ?: error("Format profil user tidak valid")
        val quota = json.optJSONObject("quota")?.let { AuthStore.parseQuotaJson(it.toString()) }
        user to quota
      }
    }

  suspend fun pullSync(
    baseUrl: String,
    token: String,
  ): Result<SyncPullResponse> =
    withContext(Dispatchers.IO) {
      runCatching {
        val json = requestJson(baseUrl, "/api/sync", "GET", token = token)
        val payload = if (json.isNull("payload")) null else json.optJSONObject("payload")
        val updatedAt = json.optString("updatedAt", "").takeIf { it.isNotBlank() }
        SyncPullResponse(payload = payload, updatedAt = updatedAt)
      }
    }

  suspend fun pushSync(
    baseUrl: String,
    token: String,
    payload: JSONObject,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val body = JSONObject().put("payload", payload)
        val json = requestJson(baseUrl, "/api/sync", "PUT", token = token, body = body)
        json.optString("updatedAt", "").ifBlank { System.currentTimeMillis().toString() }
      }
    }

  suspend fun fetchSubscription(
    baseUrl: String,
    token: String,
  ): Result<SubscriptionOverview> =
    withContext(Dispatchers.IO) {
      runCatching {
        val json = requestJson(baseUrl, "/api/subscription", "GET", token = token)
        parseSubscriptionOverview(json)
      }
    }

  suspend fun claimProTrial(
    baseUrl: String,
    token: String,
  ): Result<SubscriptionActionResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val body = JSONObject().put("action", "trial")
        val json = requestJson(baseUrl, "/api/subscription/activate", "POST", token = token, body = body)
        parseSubscriptionActionResult(json)
      }
    }

  suspend fun redeemProVoucher(
    baseUrl: String,
    token: String,
    voucherCode: String,
  ): Result<SubscriptionActionResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val body =
          JSONObject()
            .put("action", "redeem")
            .put("voucherCode", voucherCode.trim())
        val json = requestJson(baseUrl, "/api/subscription/activate", "POST", token = token, body = body)
        parseSubscriptionActionResult(json)
      }
    }

  suspend fun requestProUpgrade(
    baseUrl: String,
    token: String,
    planCode: String,
  ): Result<SubscriptionActionResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val body =
          JSONObject()
            .put("action", "request_upgrade")
            .put("planCode", planCode.trim())
        val json = requestJson(baseUrl, "/api/subscription/activate", "POST", token = token, body = body)
        parseSubscriptionActionResult(json)
      }
    }

  suspend fun cancelProSubscription(
    baseUrl: String,
    token: String,
  ): Result<SubscriptionActionResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val json = requestJson(baseUrl, "/api/subscription/cancel", "POST", token = token, body = JSONObject())
        parseSubscriptionActionResult(json)
      }
    }

  suspend fun updateProfile(
    baseUrl: String,
    token: String,
    name: String,
    currentPassword: String? = null,
    newPassword: String? = null,
  ): Result<Pair<AuthUser, String>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val body = JSONObject().put("name", name.trim())
        if (!newPassword.isNullOrBlank()) {
          body.put("currentPassword", currentPassword.orEmpty())
          body.put("newPassword", newPassword)
        }
        val json = requestJson(baseUrl, "/api/auth/me", "PATCH", token = token, body = body)
        val user =
          AuthStore.parseUserJson(json.getJSONObject("user").toString())
            ?: error("Format profil user tidak valid")
        val msg = json.optString("message", "Profil diperbarui.")
        user to msg
      }
    }

  suspend fun deleteAccount(
    baseUrl: String,
    token: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val json = requestJson(baseUrl, "/api/auth/me", "DELETE", token = token)
        json.optString("message", "Akun berhasil dihapus.")
      }
    }

  suspend fun createSharedBill(
    baseUrl: String,
    token: String?,
    existingCode: String?,
    billTitle: String,
    payload: JSONObject,
  ): Result<SharedBillLinkResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val body =
          JSONObject()
            .put("billTitle", billTitle.ifBlank { "Split Bill BagiRata" })
            .put("payload", payload)
        if (!existingCode.isNullOrBlank()) {
          body.put("code", existingCode.trim())
        }
        val json = requestJson(baseUrl, "/api/bills", "POST", token = token?.takeIf { it.isNotBlank() }, body = body)
        val code = json.optString("code", "").trim()
        val url = json.optString("url", "").trim()
        if (code.isBlank() || url.isBlank()) error("Link tagihan gagal dibuat.")
        SharedBillLinkResult(code = code, url = url)
      }
    }

  fun scanReceiptProxy(
    baseUrl: String,
    token: String,
    imageBase64: String,
  ): CloudJsonResponse {
    val body =
      JSONObject()
        .put("imageBase64", imageBase64)
        .put("mimeType", "image/jpeg")
    val json = requestJson(baseUrl, "/api/ai/scan-receipt", "POST", token = token, body = body, readTimeoutMs = 45_000)
    val quota = json.optJSONObject("quota")?.let { AuthStore.parseQuotaJson(it.toString()) }
    return CloudJsonResponse(rawJson = json.toString(), quota = quota)
  }

  fun extractAudioProxy(
    baseUrl: String,
    token: String,
    audioBase64: String,
    format: String,
    knownPersonNames: List<String>,
  ): CloudJsonResponse {
    val namesArr = JSONArray().apply { knownPersonNames.forEach { put(it) } }
    val body =
      JSONObject()
        .put("audioBase64", audioBase64)
        .put("format", format)
        .put("knownPersonNames", namesArr)
    val json = requestJson(baseUrl, "/api/ai/extract-audio", "POST", token = token, body = body, readTimeoutMs = 55_000)
    val quota = json.optJSONObject("quota")?.let { AuthStore.parseQuotaJson(it.toString()) }
    return CloudJsonResponse(rawJson = json.toString(), quota = quota)
  }

  fun matchOrdersProxy(
    baseUrl: String,
    token: String,
    receiptItems: JSONArray,
    bookedOrders: JSONArray,
  ): CloudJsonResponse {
    val body =
      JSONObject()
        .put("receiptItems", receiptItems)
        .put("bookedOrders", bookedOrders)
    val json = requestJson(baseUrl, "/api/ai/match-orders", "POST", token = token, body = body, readTimeoutMs = 35_000)
    val quota = json.optJSONObject("quota")?.let { AuthStore.parseQuotaJson(it.toString()) }
    return CloudJsonResponse(rawJson = json.toString(), quota = quota)
  }

  fun generateNarrativesProxy(
    baseUrl: String,
    token: String,
    billTitle: String,
    people: JSONArray,
  ): CloudJsonResponse {
    val body =
      JSONObject()
        .put("billTitle", billTitle)
        .put("people", people)
    val json = requestJson(baseUrl, "/api/ai/narratives", "POST", token = token, body = body, readTimeoutMs = 35_000)
    val quota = json.optJSONObject("quota")?.let { AuthStore.parseQuotaJson(it.toString()) }
    return CloudJsonResponse(rawJson = json.toString(), quota = quota)
  }

  private fun parseSubscriptionOverview(json: JSONObject): SubscriptionOverview {
    val user =
      AuthStore.parseUserJson(json.getJSONObject("user").toString())
        ?: error("Data user langganan tidak valid")
    val quota = json.optJSONObject("quota")?.let { AuthStore.parseQuotaJson(it.toString()) }
    val plansArr = json.optJSONArray("plans") ?: JSONArray()
    val plans = mutableListOf<SubscriptionPlanItem>()
    for (i in 0 until plansArr.length()) {
      val obj = plansArr.getJSONObject(i)
      val featArr = obj.optJSONArray("features") ?: JSONArray()
      val features = mutableListOf<String>()
      for (j in 0 until featArr.length()) {
        val f = featArr.optString(j, "").trim()
        if (f.isNotBlank()) features.add(f)
      }
      plans.add(
        SubscriptionPlanItem(
          code = obj.optString("code", ""),
          name = obj.optString("name", ""),
          priceIdr = obj.optLong("priceIdr", 0L),
          durationDays = obj.optInt("durationDays", 30),
          dailyAiLimit = obj.optInt("dailyAiLimit", 300),
          badge = obj.optString("badge", ""),
          features = features,
        )
      )
    }
    val activeSub = json.optJSONObject("activeSubscription")
    val pendingSub = json.optJSONObject("pendingSubscription")
    return SubscriptionOverview(
      user = user,
      quota = quota,
      canClaimTrial = json.optBoolean("canClaimTrial", false),
      trialDays = json.optInt("trialDays", 7),
      plans = plans,
      pendingReferenceCode = pendingSub?.optString("referenceCode", "")?.takeIf { it.isNotBlank() && it != "null" },
      activePlanCode = activeSub?.optString("planCode", "")?.takeIf { it.isNotBlank() && it != "null" },
      activeExpiresAt = activeSub?.optString("expiresAt", "")?.takeIf { it.isNotBlank() && it != "null" } ?: user.planExpiresAt,
    )
  }

  private fun parseSubscriptionActionResult(json: JSONObject): SubscriptionActionResult {
    return SubscriptionActionResult(
      overview = parseSubscriptionOverview(json),
      message = json.optString("message", "Berhasil diperbarui."),
      activated = json.optBoolean("activated", false),
      referenceCode = json.optString("referenceCode", "").takeIf { it.isNotBlank() && it != "null" },
    )
  }

  private fun parseAuthResponse(json: JSONObject): AuthResponse {
    val token = json.optString("token", "").trim()
    val userObj = json.optJSONObject("user") ?: error("Respons login tidak lengkap")
    val user = AuthStore.parseUserJson(userObj.toString()) ?: error("Data user tidak valid")
    val quota = json.optJSONObject("quota")?.let { AuthStore.parseQuotaJson(it.toString()) }
    if (token.isBlank()) error("Token login kosong")
    return AuthResponse(token = token, user = user, quota = quota)
  }

  private fun requestJson(
    baseUrl: String,
    path: String,
    method: String,
    token: String? = null,
    body: JSONObject? = null,
    readTimeoutMs: Int = 25_000,
  ): JSONObject {
    val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { AuthSession.DEFAULT_BACKEND_URL }
    val url = URL("$cleanBase$path")
    val conn =
      (url.openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 20_000
        readTimeout = readTimeoutMs
        setRequestProperty("Accept", "application/json")
        if (!token.isNullOrBlank()) {
          setRequestProperty("Authorization", "Bearer ${token.trim()}")
        }
        if (body != null) {
          doOutput = true
          setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
      }

    if (body != null) {
      conn.outputStream.use { os ->
        os.write(body.toString().toByteArray(Charsets.UTF_8))
      }
    }

    val statusCode = conn.responseCode
    val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
    val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
    conn.disconnect()

    if (statusCode !in 200..299) {
      val parsedErr = runCatching { JSONObject(responseText) }.getOrNull()
      val errMsg =
        parsedErr?.optString("error", "")?.trim().takeIf { !it.isNullOrBlank() }
          ?: "Server error (HTTP $statusCode)"
      val errCode = parsedErr?.optString("code", "")?.trim().orEmpty()
      if (statusCode == 429 || errCode.equals("QUOTA_EXCEEDED", ignoreCase = true)) {
        val quota = parsedErr?.optJSONObject("quota")?.let { AuthStore.parseQuotaJson(it.toString()) }
        throw QuotaExceededException(errMsg, quota)
      }
      error(errMsg)
    }

    return JSONObject(responseText)
  }
}
