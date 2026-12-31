package com.bagirata.app.data

import android.content.Context
import org.json.JSONObject

data class AuthUser(
  val id: String,
  val email: String,
  val name: String,
  val avatarUrl: String? = null,
  val plan: String = "free",
  val dailyAiLimit: Int = 30,
  val planExpiresAt: String? = null,
) {
  val isPro: Boolean
    get() = plan.equals("pro", ignoreCase = true)
}

data class CloudAiQuota(
  val used: Int = 0,
  val limit: Int = 30,
  val remaining: Int = 30,
  val usageDate: String = "",
  val serverAiReady: Boolean = false,
  val provider: String = "",
  val model: String = "",
)

data class AuthSession(
  val token: String = "",
  val user: AuthUser? = null,
  val quota: CloudAiQuota? = null,
  val backendUrl: String = DEFAULT_BACKEND_URL,
  val googleWebClientId: String = DEFAULT_GOOGLE_WEB_CLIENT_ID,
  val lastSyncedAt: String? = null,
  val hasDismissedAuthPrompt: Boolean = false,
) {
  val isLoggedIn: Boolean
    get() = token.isNotBlank() && user != null

  val effectiveBackendUrl: String
    get() = backendUrl.trim().trimEnd('/').ifBlank { DEFAULT_BACKEND_URL }

  val effectiveGoogleWebClientId: String
    get() = googleWebClientId.trim().ifBlank { DEFAULT_GOOGLE_WEB_CLIENT_ID }

  companion object {
    const val DEFAULT_BACKEND_URL = "https://bagirata-kappa.vercel.app"
    const val DEFAULT_GOOGLE_WEB_CLIENT_ID =
      "574050803709-jedb13e7m642f4egaeoouh6p53g140n3.apps.googleusercontent.com"
  }
}

object AuthStore {
  private const val PREFS_NAME = "bagirata_prefs"
  private const val KEY_AUTH_TOKEN = "auth_jwt_token_v1"
  private const val KEY_AUTH_USER = "auth_user_json_v1"
  private const val KEY_AUTH_QUOTA = "auth_quota_json_v1"
  private const val KEY_BACKEND_URL = "auth_backend_url_v1"
  private const val KEY_GOOGLE_WEB_CLIENT_ID = "auth_google_web_client_id_v1"
  private const val KEY_LAST_SYNCED_AT = "auth_last_synced_at_v1"
  private const val KEY_DISMISSED_AUTH_PROMPT = "auth_dismissed_prompt_v1"

  fun loadSession(context: Context): AuthSession {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val token = prefs.getString(KEY_AUTH_TOKEN, "")?.trim().orEmpty()
    val userJson = prefs.getString(KEY_AUTH_USER, null)
    val quotaJson = prefs.getString(KEY_AUTH_QUOTA, null)
    val backendUrl =
      prefs
        .getString(KEY_BACKEND_URL, AuthSession.DEFAULT_BACKEND_URL)
        ?.trim()
        .orEmpty()
        .ifBlank { AuthSession.DEFAULT_BACKEND_URL }
    val googleClientId =
      prefs
        .getString(KEY_GOOGLE_WEB_CLIENT_ID, AuthSession.DEFAULT_GOOGLE_WEB_CLIENT_ID)
        ?.trim()
        .orEmpty()
        .ifBlank { AuthSession.DEFAULT_GOOGLE_WEB_CLIENT_ID }
    val lastSyncedAt = prefs.getString(KEY_LAST_SYNCED_AT, null)?.takeIf { it.isNotBlank() }
    val dismissed = prefs.getBoolean(KEY_DISMISSED_AUTH_PROMPT, false)

    val user = userJson?.let { parseUserJson(it) }
    val quota = quotaJson?.let { parseQuotaJson(it) }

    return AuthSession(
      token = if (user != null) token else "",
      user = if (token.isNotBlank()) user else null,
      quota = quota,
      backendUrl = backendUrl,
      googleWebClientId = googleClientId,
      lastSyncedAt = lastSyncedAt,
      hasDismissedAuthPrompt = dismissed,
    )
  }

  fun saveLogin(context: Context, token: String, user: AuthUser, quota: CloudAiQuota?) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs
      .edit()
      .putString(KEY_AUTH_TOKEN, token.trim())
      .putString(KEY_AUTH_USER, serializeUser(user))
      .apply {
        if (quota != null) putString(KEY_AUTH_QUOTA, serializeQuota(quota))
      }
      .putBoolean(KEY_DISMISSED_AUTH_PROMPT, true)
      .apply()
  }

  fun saveQuota(context: Context, quota: CloudAiQuota) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_AUTH_QUOTA, serializeQuota(quota)).apply()
  }

  fun saveLastSyncedAt(context: Context, isoTimestamp: String) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_LAST_SYNCED_AT, isoTimestamp).apply()
  }

  fun saveBackendUrl(context: Context, url: String) {
    val clean = url.trim().trimEnd('/').ifBlank { AuthSession.DEFAULT_BACKEND_URL }
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_BACKEND_URL, clean).apply()
  }

  fun saveGoogleWebClientId(context: Context, clientId: String) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_GOOGLE_WEB_CLIENT_ID, clientId.trim()).apply()
  }

  fun markAuthPromptDismissed(context: Context) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putBoolean(KEY_DISMISSED_AUTH_PROMPT, true).apply()
  }

  fun clearLogin(context: Context) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs
      .edit()
      .remove(KEY_AUTH_TOKEN)
      .remove(KEY_AUTH_USER)
      .remove(KEY_AUTH_QUOTA)
      .remove(KEY_LAST_SYNCED_AT)
      .apply()
  }

  internal fun serializeUser(user: AuthUser): String =
    JSONObject()
      .put("id", user.id)
      .put("email", user.email)
      .put("name", user.name)
      .put("avatarUrl", user.avatarUrl.orEmpty())
      .put("plan", user.plan)
      .put("dailyAiLimit", user.dailyAiLimit)
      .put("planExpiresAt", user.planExpiresAt.orEmpty())
      .toString()

  internal fun parseUserJson(raw: String): AuthUser? =
    runCatching {
      val obj = JSONObject(raw)
      val id = obj.optString("id", "").trim()
      val email = obj.optString("email", "").trim()
      if (id.isBlank() || email.isBlank()) return null
      AuthUser(
        id = id,
        email = email,
        name = obj.optString("name", email.substringBefore("@")).ifBlank { email.substringBefore("@") },
        avatarUrl = obj.optString("avatarUrl", "").takeIf { it.isNotBlank() },
        plan = obj.optString("plan", "free").ifBlank { "free" },
        dailyAiLimit = obj.optInt("dailyAiLimit", 30).coerceAtLeast(1),
        planExpiresAt = obj.optString("planExpiresAt", "").takeIf { it.isNotBlank() && it != "null" },
      )
    }.getOrNull()

  internal fun serializeQuota(quota: CloudAiQuota): String =
    JSONObject()
      .put("used", quota.used)
      .put("limit", quota.limit)
      .put("remaining", quota.remaining)
      .put("usageDate", quota.usageDate)
      .put("serverAiReady", quota.serverAiReady)
      .put("provider", quota.provider)
      .put("model", quota.model)
      .toString()

  internal fun parseQuotaJson(raw: String): CloudAiQuota? =
    runCatching {
      val obj = JSONObject(raw)
      CloudAiQuota(
        used = obj.optInt("used", 0).coerceAtLeast(0),
        limit = obj.optInt("limit", 30).coerceAtLeast(1),
        remaining = obj.optInt("remaining", 0).coerceAtLeast(0),
        usageDate = obj.optString("usageDate", ""),
        serverAiReady = obj.optBoolean("serverAiReady", false),
        provider = obj.optString("provider", ""),
        model = obj.optString("model", ""),
      )
    }.getOrNull()
}
