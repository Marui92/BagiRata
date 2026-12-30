package com.bagirata.app.model

import java.util.UUID

/**
 * Represents an order recorded before the bill arrives (via audio AI or manual entry in Order Book).
 */
data class BookedOrderItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val quantity: Int = 1,
  val personIds: Set<String> = emptySet(),
  val isShared: Boolean = false,
)

/**
 * Persisted pre-bill Order Book session so users can record orders when ordering,
 * close the app while eating, and resume when the receipt arrives.
 */
data class OrderBookSession(
  val billTitle: String = "Makan Bareng",
  val people: List<Person> = emptyList(),
  val bookedOrders: List<BookedOrderItem> = emptyList(),
  val transcriptNotes: List<String> = emptyList(),
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
) {
  val hasContent: Boolean
    get() = bookedOrders.isNotEmpty() || people.isNotEmpty() || transcriptNotes.isNotEmpty()
}

/**
 * Raw extracted order entry from Gemini audio multimodal or offline speech parser
 * before being merged with registered contacts/people.
 */
data class ExtractedOrderEntry(
  val itemName: String,
  val quantity: Int = 1,
  val personNames: List<String> = emptyList(),
  val isShared: Boolean = false,
)

data class ExtractedAudioOrders(
  val transcript: String,
  val orders: List<ExtractedOrderEntry>,
)

data class AutoMatchResult(
  val resolvedItems: List<BillItem>,
  val matchedItemCount: Int,
  val unmatchedItemCount: Int,
  val splitItemCount: Int,
  val usedAi: Boolean,
)
