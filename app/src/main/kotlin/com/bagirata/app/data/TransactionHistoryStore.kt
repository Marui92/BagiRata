package com.bagirata.app.data

import android.content.Context
import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.BillItem
import com.bagirata.app.model.Person
import com.bagirata.app.model.TransactionRecord
import org.json.JSONArray
import org.json.JSONObject

object TransactionHistoryStore {
  private const val PREFS_NAME = "bagirata_prefs"
  private const val KEY_HISTORY = "transaction_history_v1"
  private const val MAX_RECORDS = 100

  fun loadAll(context: Context): List<TransactionRecord> {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
    return deserializeList(raw).sortedByDescending { it.createdAtEpochMs }
  }

  fun upsert(context: Context, record: TransactionRecord): List<TransactionRecord> {
    val current = loadAll(context).toMutableList()
    val existingIdx = current.indexOfFirst { it.id == record.id }
    if (existingIdx >= 0) {
      val preservedCreatedAt = current[existingIdx].createdAtEpochMs
      current[existingIdx] = record.copy(createdAtEpochMs = preservedCreatedAt)
    } else {
      current.add(0, record)
    }
    val trimmed = current.sortedByDescending { it.createdAtEpochMs }.take(MAX_RECORDS)
    saveAll(context, trimmed)
    return trimmed
  }

  fun delete(context: Context, transactionId: String): List<TransactionRecord> {
    val updated = loadAll(context).filterNot { it.id == transactionId }
    saveAll(context, updated)
    return updated
  }

  fun clearAll(context: Context) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().remove(KEY_HISTORY).apply()
  }

  fun saveAll(context: Context, records: List<TransactionRecord>) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_HISTORY, serializeList(records.sortedByDescending { it.createdAtEpochMs }.take(MAX_RECORDS))).apply()
  }

  internal fun serializeList(records: List<TransactionRecord>): String {
    val arr = JSONArray()
    for (rec in records) {
      val itemsArr = JSONArray()
      for (item in rec.items) {
        val assigneesArr = JSONArray()
        item.assignedPersonIds.forEach { assigneesArr.put(it) }
        itemsArr.put(
          JSONObject()
            .put("id", item.id)
            .put("name", item.name)
            .put("quantity", item.quantity)
            .put("totalPrice", item.totalPrice)
            .put("assignedPersonIds", assigneesArr)
            .put("autoMappedFromAudio", item.autoMappedFromAudio)
        )
      }

      val peopleArr = JSONArray()
      for (person in rec.people) {
        val pObj =
          JSONObject()
            .put("id", person.id)
            .put("name", person.name)
            .put("phoneNumber", person.phoneNumber)
            .put("isSent", person.isSent)
            .put("isPaid", person.isPaid)
        if (person.sentAtEpochMs != null) {
          pObj.put("sentAtEpochMs", person.sentAtEpochMs)
        }
        if (person.paidAtEpochMs != null) {
          pObj.put("paidAtEpochMs", person.paidAtEpochMs)
        }
        peopleArr.put(pObj)
      }

      val extrasObj =
        JSONObject()
          .put("taxAmount", rec.extras.taxAmount)
          .put("serviceAmount", rec.extras.serviceAmount)
          .put("discountAmount", rec.extras.discountAmount)

      arr.put(
        JSONObject()
          .put("id", rec.id)
          .put("billTitle", rec.billTitle)
          .put("createdAtEpochMs", rec.createdAtEpochMs)
          .put("updatedAtEpochMs", rec.updatedAtEpochMs)
          .put("items", itemsArr)
          .put("people", peopleArr)
          .put("extras", extrasObj)
      )
    }
    return arr.toString()
  }

  internal fun deserializeList(raw: String): List<TransactionRecord> =
    runCatching {
      val arr = JSONArray(raw)
      val list = mutableListOf<TransactionRecord>()
      for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        val id = obj.optString("id", "").trim()
        if (id.isBlank()) continue
        val title = obj.optString("billTitle", "Split Bill").ifBlank { "Split Bill" }
        val createdAt = obj.optLong("createdAtEpochMs", System.currentTimeMillis())
        val updatedAt = obj.optLong("updatedAtEpochMs", createdAt)

        val items = mutableListOf<BillItem>()
        val itemsArr = obj.optJSONArray("items") ?: JSONArray()
        for (j in 0 until itemsArr.length()) {
          val iObj = itemsArr.getJSONObject(j)
          val assignees = mutableSetOf<String>()
          val aArr = iObj.optJSONArray("assignedPersonIds") ?: JSONArray()
          for (k in 0 until aArr.length()) {
            val pid = aArr.optString(k, "").trim()
            if (pid.isNotBlank()) assignees.add(pid)
          }
          items.add(
            BillItem(
              id = iObj.optString("id", ""),
              name = iObj.optString("name", ""),
              quantity = iObj.optInt("quantity", 1).coerceAtLeast(1),
              totalPrice = iObj.optLong("totalPrice", 0L).coerceAtLeast(0L),
              assignedPersonIds = assignees,
              autoMappedFromAudio = iObj.optBoolean("autoMappedFromAudio", false),
            )
          )
        }

        val people = mutableListOf<Person>()
        val peopleArr = obj.optJSONArray("people") ?: JSONArray()
        for (j in 0 until peopleArr.length()) {
          val pObj = peopleArr.getJSONObject(j)
          val sentAt = if (pObj.has("sentAtEpochMs") && !pObj.isNull("sentAtEpochMs")) pObj.optLong("sentAtEpochMs") else null
          val paidAt = if (pObj.has("paidAtEpochMs") && !pObj.isNull("paidAtEpochMs")) pObj.optLong("paidAtEpochMs") else null
          people.add(
            Person(
              id = pObj.optString("id", ""),
              name = pObj.optString("name", ""),
              phoneNumber = pObj.optString("phoneNumber", ""),
              isSent = pObj.optBoolean("isSent", false),
              sentAtEpochMs = sentAt,
              isPaid = pObj.optBoolean("isPaid", false),
              paidAtEpochMs = paidAt,
            )
          )
        }

        val extrasObj = obj.optJSONObject("extras")
        val extras =
          BillExtras(
            taxAmount = extrasObj?.optLong("taxAmount", 0L)?.coerceAtLeast(0L) ?: 0L,
            serviceAmount = extrasObj?.optLong("serviceAmount", 0L)?.coerceAtLeast(0L) ?: 0L,
            discountAmount = extrasObj?.optLong("discountAmount", 0L)?.coerceAtLeast(0L) ?: 0L,
          )

        list.add(
          TransactionRecord(
            id = id,
            billTitle = title,
            createdAtEpochMs = createdAt,
            updatedAtEpochMs = updatedAt,
            items = items,
            people = people,
            extras = extras,
          )
        )
      }
      list
    }.getOrDefault(emptyList())
}
