package com.bagirata.app.data

import android.content.Context

enum class AiProvider(val displayName: String) {
  GEMINI("Gemini AI"),
  OPENROUTER("OpenRouter"),
}

data class AiConfig(
  val provider: AiProvider = AiProvider.GEMINI,
  val geminiApiKey: String = "",
  val openRouterApiKey: String = "",
  val openRouterModel: String = DEFAULT_OPENROUTER_MODEL,
) {
  val activeApiKey: String
    get() =
      when (provider) {
        AiProvider.GEMINI -> geminiApiKey
        AiProvider.OPENROUTER -> openRouterApiKey
      }

  val isConfigured: Boolean
    get() = activeApiKey.isNotBlank()

  val activeProviderLabel: String
    get() = provider.displayName

  val effectiveOpenRouterModel: String
    get() = openRouterModel.trim().ifBlank { DEFAULT_OPENROUTER_MODEL }

  companion object {
    const val DEFAULT_OPENROUTER_MODEL = "google/gemini-2.5-flash-lite"

    val RECOMMENDED_OPENROUTER_MODELS =
      listOf(
        "google/gemini-2.5-flash-lite",
        "google/gemini-2.5-flash",
        "openai/gpt-4o-mini",
      )
  }
}

object ApiKeyStore {
  private const val PREFS_NAME = "bagirata_prefs"
  private const val KEY_AI_PROVIDER = "ai_provider"
  private const val KEY_GEMINI_API = "gemini_api_key"
  private const val KEY_OPENROUTER_API = "openrouter_api_key"
  private const val KEY_OPENROUTER_MODEL = "openrouter_model"

  fun getAiProvider(context: Context): AiProvider {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_AI_PROVIDER, AiProvider.GEMINI.name)
    return runCatching { AiProvider.valueOf(raw ?: AiProvider.GEMINI.name) }
      .getOrDefault(AiProvider.GEMINI)
  }

  fun setAiProvider(context: Context, provider: AiProvider) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_AI_PROVIDER, provider.name).apply()
  }

  fun getGeminiApiKey(context: Context): String {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getString(KEY_GEMINI_API, "")?.trim().orEmpty()
  }

  fun setGeminiApiKey(context: Context, apiKey: String) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_GEMINI_API, apiKey.trim()).apply()
  }

  fun getOpenRouterApiKey(context: Context): String {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getString(KEY_OPENROUTER_API, "")?.trim().orEmpty()
  }

  fun setOpenRouterApiKey(context: Context, apiKey: String) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_OPENROUTER_API, apiKey.trim()).apply()
  }

  fun getOpenRouterModel(context: Context): String {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs
      .getString(KEY_OPENROUTER_MODEL, AiConfig.DEFAULT_OPENROUTER_MODEL)
      ?.trim()
      .orEmpty()
      .ifBlank { AiConfig.DEFAULT_OPENROUTER_MODEL }
  }

  fun setOpenRouterModel(context: Context, model: String) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val clean = model.trim().ifBlank { AiConfig.DEFAULT_OPENROUTER_MODEL }
    prefs.edit().putString(KEY_OPENROUTER_MODEL, clean).apply()
  }

  fun getAiConfig(context: Context): AiConfig {
    return AiConfig(
      provider = getAiProvider(context),
      geminiApiKey = getGeminiApiKey(context),
      openRouterApiKey = getOpenRouterApiKey(context),
      openRouterModel = getOpenRouterModel(context),
    )
  }

  fun saveAiConfig(context: Context, config: AiConfig) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs
      .edit()
      .putString(KEY_AI_PROVIDER, config.provider.name)
      .putString(KEY_GEMINI_API, config.geminiApiKey.trim())
      .putString(KEY_OPENROUTER_API, config.openRouterApiKey.trim())
      .putString(KEY_OPENROUTER_MODEL, config.effectiveOpenRouterModel)
      .apply()
  }
}
