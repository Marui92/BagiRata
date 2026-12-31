package com.bagirata.app

import com.bagirata.app.audio.GeminiOrderExtractor
import com.bagirata.app.data.AiConfig
import com.bagirata.app.data.AiProvider
import com.bagirata.app.data.OpenRouterClient
import com.bagirata.app.domain.OrderBookMatcher
import com.bagirata.app.domain.WhatsAppNarrativeGenerator
import com.bagirata.app.model.WhatsAppNarrativeMode
import com.bagirata.app.ocr.GeminiReceiptScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenRouterUnitTest {

  @Test
  fun aiConfig_resolvesActiveKeyAndDefaultModel() {
    val geminiActive =
      AiConfig(
        provider = AiProvider.GEMINI,
        geminiApiKey = "AIza-test",
        openRouterApiKey = "sk-or-v1-test",
      )
    assertTrue(geminiActive.isConfigured)
    assertEquals("AIza-test", geminiActive.activeApiKey)
    assertEquals("Gemini AI", geminiActive.activeProviderLabel)

    val openRouterActive =
      AiConfig(
        provider = AiProvider.OPENROUTER,
        geminiApiKey = "",
        openRouterApiKey = "sk-or-v1-test",
        openRouterModel = "  ",
      )
    assertTrue(openRouterActive.isConfigured)
    assertEquals("sk-or-v1-test", openRouterActive.activeApiKey)
    assertEquals("OpenRouter", openRouterActive.activeProviderLabel)
    assertEquals(AiConfig.DEFAULT_OPENROUTER_MODEL, openRouterActive.effectiveOpenRouterModel)

    val unconfigured = AiConfig(provider = AiProvider.OPENROUTER, geminiApiKey = "AIza-test", openRouterApiKey = "")
    assertFalse(unconfigured.isConfigured)
  }

  @Test
  fun openRouterClient_extractsJsonFromFencedAndArrayResponses() {
    val fencedResponse =
      """
      {
        "choices": [
          {
            "message": {
              "role": "assistant",
              "content": "Berikut hasil JSON:\n```json\n{\"merchant\":\"Warung Kopi\",\"items\":[{\"name\":\"Nasi Goreng\",\"quantity\":1,\"total_price\":35000}],\"tax\":3500,\"service\":0,\"discount\":0}\n```"
            }
          }
        ]
      }
      """.trimIndent()

    val extractedReceiptJson = OpenRouterClient.extractJsonContent(fencedResponse)
    val receipt = GeminiReceiptScanner.parseReceiptJson(extractedReceiptJson)
    assertEquals("Warung Kopi", receipt.detectedMerchant)
    assertEquals(1, receipt.items.size)
    assertEquals("Nasi Goreng", receipt.items[0].name)
    assertEquals(35000L, receipt.items[0].totalPrice)
    assertEquals(3500L, receipt.extras.taxAmount)

    val arrayContentResponse =
      """
      {
        "choices": [
          {
            "message": {
              "content": [
                {"type": "text", "text": "{\"transcript\":\"Rizky pesan es teh\",\"orders\":[{\"item_name\":\"Es Teh\",\"quantity\":2,\"person_names\":[\"Mas Rizky\"],\"is_shared\":false}]}"}
              ]
            }
          }
        ]
      }
      """.trimIndent()

    val extractedOrderJson = OpenRouterClient.extractJsonContent(arrayContentResponse)
    val orders = GeminiOrderExtractor.parseOrderJson(extractedOrderJson)
    assertEquals("Rizky pesan es teh", orders.transcript)
    assertEquals(1, orders.orders.size)
    assertEquals(listOf("Rizky"), orders.orders[0].personNames)
    assertEquals(2, orders.orders[0].quantity)
  }

  @Test
  fun openRouterJsonParsers_handleMatchingNarrativesAndErrors() {
    val matchJson =
      """{"matches":[{"bill_index":0,"allocations":[{"person_ids":["p1","p2"],"quantity":1,"is_shared":true}]}]}"""
    val allocs = OrderBookMatcher.parseMatchJson(matchJson, setOf("p1", "p2"))
    assertEquals(1, allocs[0]?.size)
    assertEquals(setOf("p1", "p2"), allocs[0]?.first()?.personIds)
    assertTrue(allocs[0]?.first()?.isShared == true)

    val narrativeJson = """{"notes":[{"person_id":"p1","note":"Jangan lupa minum air putih ya! 💧"}]}"""
    val notes =
      WhatsAppNarrativeGenerator.parseNarrativesJson(
        narrativeJson,
        mapOf("p1" to WhatsAppNarrativeMode.HEALTH),
      )
    assertEquals("Jangan lupa minum air putih ya! 💧", notes["p1"]?.text)
    assertTrue(notes["p1"]?.usedAi == true)

    val errMsg = OpenRouterClient.parseErrorMessage("""{"error":{"message":"Invalid API key"}}""", 401)
    assertEquals("Invalid API key", errMsg)
  }
}
