package com.bagirata.app.data

import android.content.Context

object ApiKeyStore {
  private const val PREFS_NAME = "bagirata_prefs"
  private const val KEY_GEMINI_API = "gemini_api_key"

  fun getGeminiApiKey(context: Context): String {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getString(KEY_GEMINI_API, "")?.trim().orEmpty()
  }

  fun setGeminiApiKey(context: Context, apiKey: String) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_GEMINI_API, apiKey.trim()).apply()
  }
}
