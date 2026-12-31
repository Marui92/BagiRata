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
      val errMsg =
        runCatching { JSONObject(responseText).optString("error", "").trim() }
          .getOrNull()
          .takeIf { !it.isNullOrBlank() }
          ?: "Server error (HTTP $statusCode)"
      error(errMsg)
    }

    return JSONObject(responseText)
  }
}
