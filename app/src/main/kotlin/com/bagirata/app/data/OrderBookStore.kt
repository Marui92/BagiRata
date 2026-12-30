package com.bagirata.app.data

import android.content.Context
import com.bagirata.app.model.BookedOrderItem
import com.bagirata.app.model.OrderBookSession
import com.bagirata.app.model.Person
import org.json.JSONArray
import org.json.JSONObject

object OrderBookStore {
  private const val PREFS_NAME = "bagirata_prefs"
  private const val KEY_ACTIVE_SESSION = "active_order_book_session_v1"

  fun saveSession(context: Context, session: OrderBookSession) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    if (!session.hasContent) {
      prefs.edit().remove(KEY_ACTIVE_SESSION).apply()
      return
    }
    prefs.edit().putString(KEY_ACTIVE_SESSION, serializeSession(session)).apply()
  }

  fun loadSession(context: Context): OrderBookSession? {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_ACTIVE_SESSION, null) ?: return null
    return deserializeSession(raw)?.takeIf { it.hasContent }
  }

  fun clearSession(context: Context) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().remove(KEY_ACTIVE_SESSION).apply()
  }

  internal fun serializeSession(session: OrderBookSession): String {
    val root = JSONObject()
    root.put("billTitle", session.billTitle)
    root.put("updatedAtEpochMs", session.updatedAtEpochMs)

    val peopleArr = JSONArray()
    for (p in session.people) {
      peopleArr.put(
        JSONObject()
          .put("id", p.id)
          .put("name", p.name)
          .put("phoneNumber", p.phoneNumber)
          .put("isSent", p.isSent)
      )
    }
    root.put("people", peopleArr)

    val ordersArr = JSONArray()
    for (o in session.bookedOrders) {
      val personIdsArr = JSONArray()
      o.personIds.forEach { personIdsArr.put(it) }
      ordersArr.put(
        JSONObject()
          .put("id", o.id)
          .put("name", o.name)
          .put("quantity", o.quantity)
          .put("personIds", personIdsArr)
          .put("isShared", o.isShared)
      )
    }
    root.put("bookedOrders", ordersArr)

    val transcriptsArr = JSONArray()
    session.transcriptNotes.forEach { transcriptsArr.put(it) }
    root.put("transcriptNotes", transcriptsArr)

    return root.toString()
  }

  internal fun deserializeSession(json: String): OrderBookSession? =
    runCatching {
      val root = JSONObject(json)
      val billTitle = root.optString("billTitle", "Makan Bareng")
      val updatedAt = root.optLong("updatedAtEpochMs", System.currentTimeMillis())

      val people = mutableListOf<Person>()
      val peopleArr = root.optJSONArray("people") ?: JSONArray()
      for (i in 0 until peopleArr.length()) {
        val obj = peopleArr.getJSONObject(i)
        val id = obj.optString("id", "").trim()
        val name = obj.optString("name", "").trim()
        if (id.isNotBlank() && name.isNotBlank()) {
          people.add(
            Person(
              id = id,
              name = name,
              phoneNumber = obj.optString("phoneNumber", ""),
              isSent = obj.optBoolean("isSent", false),
            )
          )
        }
      }

      val orders = mutableListOf<BookedOrderItem>()
      val ordersArr = root.optJSONArray("bookedOrders") ?: JSONArray()
      for (i in 0 until ordersArr.length()) {
        val obj = ordersArr.getJSONObject(i)
        val id = obj.optString("id", "").trim()
        val name = obj.optString("name", "").trim()
        if (id.isNotBlank() && name.isNotBlank()) {
          val pIds = mutableSetOf<String>()
          val pIdsArr = obj.optJSONArray("personIds") ?: JSONArray()
          for (j in 0 until pIdsArr.length()) {
            val pid = pIdsArr.optString(j, "").trim()
            if (pid.isNotBlank()) pIds.add(pid)
          }
          orders.add(
            BookedOrderItem(
              id = id,
              name = name,
              quantity = obj.optInt("quantity", 1).coerceAtLeast(1),
              personIds = pIds,
              isShared = obj.optBoolean("isShared", pIds.size > 1),
            )
          )
        }
      }

      val transcripts = mutableListOf<String>()
      val transcriptsArr = root.optJSONArray("transcriptNotes") ?: JSONArray()
      for (i in 0 until transcriptsArr.length()) {
        val note = transcriptsArr.optString(i, "").trim()
        if (note.isNotBlank()) transcripts.add(note)
      }

      OrderBookSession(
        billTitle = billTitle,
        people = people,
        bookedOrders = orders,
        transcriptNotes = transcripts,
        updatedAtEpochMs = updatedAt,
      )
    }.getOrNull()
}
