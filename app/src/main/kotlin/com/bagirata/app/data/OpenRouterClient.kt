package com.bagirata.app.data

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight OpenRouter Chat Completions client (OpenAI-compatible) supporting:
 * - Text prompts
 * - Image inputs (via `image_url` data URI)
 * - Audio inputs (via `input_audio` base64 payload)
 */
object OpenRouterClient {

  private const val ENDPOINT = "https://openrouter.ai/api/v1/chat/completions"

  fun requestTextJson(
    apiKey: String,
    model: String,
    prompt: String,
    temperature: Double = 0.0,
    readTimeoutMs: Int = 30_000,
  ): String {
    val messages =
      JSONArray().put(
        JSONObject()
          .put("role", "user")
          .put("content", prompt)
      )
    return executeChatCompletion(
      apiKey = apiKey,
      model = model,
      messages = messages,
      temperature = temperature,
      readTimeoutMs = readTimeoutMs,
    )
  }

  fun requestMultimodalJson(
    apiKey: String,
    model: String,
    contentParts: JSONArray,
    temperature: Double = 0.0,
    readTimeoutMs: Int = 45_000,
  ): String {
    val messages =
      JSONArray().put(
        JSONObject()
          .put("role", "user")
          .put("content", contentParts)
      )
    return executeChatCompletion(
      apiKey = apiKey,
      model = model,
      messages = messages,
      temperature = temperature,
      readTimeoutMs = readTimeoutMs,
    )
  }

  private fun executeChatCompletion(
    apiKey: String,
    model: String,
    messages: JSONArray,
    temperature: Double,
    readTimeoutMs: Int,
  ): String {
    val firstAttempt =
      postRequest(
        apiKey = apiKey,
        model = model,
        messages = messages,
        temperature = temperature,
        includeJsonResponseFormat = true,
        readTimeoutMs = readTimeoutMs,
      )

    if (firstAttempt.statusCode in 200..299) {
      return extractJsonContent(firstAttempt.body)
    }

    // Some models on OpenRouter do not support `response_format: json_object`; retry once without it.
    if (
      firstAttempt.statusCode == 400 &&
        firstAttempt.body.contains("response_format", ignoreCase = true)
    ) {
      val fallbackAttempt =
        postRequest(
          apiKey = apiKey,
          model = model,
          messages = messages,
          temperature = temperature,
          includeJsonResponseFormat = false,
          readTimeoutMs = readTimeoutMs,
        )
      if (fallbackAttempt.statusCode in 200..299) {
        return extractJsonContent(fallbackAttempt.body)
      }
      error("OpenRouter API error: ${parseErrorMessage(fallbackAttempt.body, fallbackAttempt.statusCode)}")
    }

    error("OpenRouter API error: ${parseErrorMessage(firstAttempt.body, firstAttempt.statusCode)}")
  }

  private data class HttpResult(val statusCode: Int, val body: String)

  private fun postRequest(
    apiKey: String,
    model: String,
    messages: JSONArray,
    temperature: Double,
    includeJsonResponseFormat: Boolean,
    readTimeoutMs: Int,
  ): HttpResult {
    val requestBody =
      JSONObject().apply {
        put("model", model.trim().ifBlank { AiConfig.DEFAULT_OPENROUTER_MODEL })
        put("temperature", temperature)
        put("messages", messages)
        if (includeJsonResponseFormat) {
          put("response_format", JSONObject().put("type", "json_object"))
        }
      }

    val conn =
      (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 20_000
        readTimeout = readTimeoutMs
        doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
        setRequestProperty("HTTP-Referer", "https://bagirata.app")
        setRequestProperty("X-Title", "BagiRata")
      }

    conn.outputStream.use { os ->
      os.write(requestBody.toString().toByteArray(Charsets.UTF_8))
    }

    val statusCode = conn.responseCode
    val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
    val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
    conn.disconnect()
    return HttpResult(statusCode, body)
  }

  internal fun extractJsonContent(responseText: String): String {
    val root = JSONObject(responseText)
    val choices = root.getJSONArray("choices")
    if (choices.length() == 0) error("OpenRouter mengembalikan respons kosong")
    val message = choices.getJSONObject(0).getJSONObject("message")
    val rawContent = message.opt("content")

    val text =
      when (rawContent) {
        is String -> rawContent
        is JSONArray -> {
          buildString {
            for (i in 0 until rawContent.length()) {
              val part = rawContent.optJSONObject(i) ?: continue
              val t = part.optString("text", "")
              if (t.isNotBlank()) append(t)
            }
          }
        }
        else -> ""
      }.trim()

    if (text.isBlank()) error("Konten respons OpenRouter kosong")
    return stripJsonCodeFence(text)
  }

  internal fun stripJsonCodeFence(raw: String): String {
    var s = raw.trim()
    val fenceRegex = Regex("""```(?:json)?\s*([\s\S]*?)\s*```""", RegexOption.IGNORE_CASE)
    fenceRegex.find(s)?.let { match ->
      s = match.groupValues[1].trim()
    }
    val startObj = s.indexOf('{')
    val endObj = s.lastIndexOf('}')
    if (startObj >= 0 && endObj > startObj) {
      return s.substring(startObj, endObj + 1).trim()
    }
    return s
  }

  internal fun parseErrorMessage(responseText: String, statusCode: Int): String {
    return runCatching {
      val root = JSONObject(responseText)
      val err = root.optJSONObject("error")
      val msg = err?.optString("message", "").orEmpty().trim()
      if (msg.isNotBlank()) msg else "HTTP $statusCode"
    }.getOrDefault("HTTP $statusCode")
  }
}
