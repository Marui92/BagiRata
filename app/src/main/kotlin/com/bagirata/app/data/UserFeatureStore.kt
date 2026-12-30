package com.bagirata.app.data

import android.content.Context
import com.bagirata.app.model.FriendCircle
import com.bagirata.app.model.FriendCircleMember
import com.bagirata.app.model.PaymentAccount
import com.bagirata.app.model.PaymentProfile
import com.bagirata.app.model.Person
import com.bagirata.app.model.TripExpense
import com.bagirata.app.model.TripSession
import com.bagirata.app.model.WhatsAppNarrativeMode
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists user payment accounts (Rekening / E-Wallet + QRIS), favorite friend circles,
 * default narrative mode preference, and active multi-payer Trip sessions.
 */
object UserFeatureStore {
  private const val PREFS_NAME = "bagirata_prefs"
  private const val KEY_PAYMENT_PROFILE = "payment_profile_v1"
  private const val KEY_FRIEND_CIRCLES = "friend_circles_v1"
  private const val KEY_TRIP_SESSION = "trip_session_v1"
  private const val KEY_DEFAULT_NARRATIVE_MODE = "default_narrative_mode_v1"

  // MARK: - Default Narrative Mode

  fun loadDefaultNarrativeMode(context: Context): WhatsAppNarrativeMode {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_DEFAULT_NARRATIVE_MODE, null) ?: return WhatsAppNarrativeMode.RANDOM
    return runCatching { WhatsAppNarrativeMode.valueOf(raw) }.getOrDefault(WhatsAppNarrativeMode.RANDOM)
  }

  fun saveDefaultNarrativeMode(context: Context, mode: WhatsAppNarrativeMode) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_DEFAULT_NARRATIVE_MODE, mode.name).apply()
  }

  // MARK: - Payment Profile

  fun loadPaymentProfile(context: Context): PaymentProfile {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_PAYMENT_PROFILE, null) ?: return PaymentProfile()
    return runCatching {
      val root = JSONObject(raw)
      val accounts = mutableListOf<PaymentAccount>()
      val arr = root.optJSONArray("accounts") ?: JSONArray()
      for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        accounts.add(
          PaymentAccount(
            id = obj.optString("id"),
            provider = obj.optString("provider"),
            accountNumber = obj.optString("accountNumber"),
            accountHolder = obj.optString("accountHolder"),
            isEnabled = obj.optBoolean("isEnabled", true),
          )
        )
      }
      val qris = root.optString("qrisImagePath", "").takeIf { it.isNotBlank() }
      PaymentProfile(
        accounts = accounts,
        qrisImagePath = qris,
        includeInWhatsApp = root.optBoolean("includeInWhatsApp", true),
      )
    }.getOrDefault(PaymentProfile())
  }

  fun savePaymentProfile(context: Context, profile: PaymentProfile) {
    val root = JSONObject()
    val arr = JSONArray()
    for (acc in profile.accounts) {
      arr.put(
        JSONObject()
          .put("id", acc.id)
          .put("provider", acc.provider)
          .put("accountNumber", acc.accountNumber)
          .put("accountHolder", acc.accountHolder)
          .put("isEnabled", acc.isEnabled)
      )
    }
    root.put("accounts", arr)
    root.put("qrisImagePath", profile.qrisImagePath.orEmpty())
    root.put("includeInWhatsApp", profile.includeInWhatsApp)
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_PAYMENT_PROFILE, root.toString()).apply()
  }

  // MARK: - Friend Circles / Groups

  fun loadFriendCircles(context: Context): List<FriendCircle> {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_FRIEND_CIRCLES, null) ?: return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      val list = mutableListOf<FriendCircle>()
      for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        val members = mutableListOf<FriendCircleMember>()
        val mArr = obj.optJSONArray("members") ?: JSONArray()
        for (j in 0 until mArr.length()) {
          val mObj = mArr.getJSONObject(j)
          members.add(
            FriendCircleMember(
              id = mObj.optString("id"),
              name = mObj.optString("name"),
              phoneNumber = mObj.optString("phoneNumber"),
            )
          )
        }
        list.add(
          FriendCircle(
            id = obj.optString("id"),
            name = obj.optString("name"),
            emoji = obj.optString("emoji", "👥"),
            members = members,
          )
        )
      }
      list
    }.getOrDefault(emptyList())
  }

  fun saveFriendCircles(context: Context, circles: List<FriendCircle>) {
    val arr = JSONArray()
    for (circle in circles) {
      val mArr = JSONArray()
      for (m in circle.members) {
        mArr.put(
          JSONObject()
            .put("id", m.id)
            .put("name", m.name)
            .put("phoneNumber", m.phoneNumber)
        )
      }
      arr.put(
        JSONObject()
          .put("id", circle.id)
          .put("name", circle.name)
          .put("emoji", circle.emoji)
          .put("members", mArr)
      )
    }
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_FRIEND_CIRCLES, arr.toString()).apply()
  }

  // MARK: - Trip / Multi-Payer Session

  fun loadTripSession(context: Context): TripSession {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_TRIP_SESSION, null) ?: return TripSession()
    return runCatching {
      val root = JSONObject(raw)
      val people = mutableListOf<Person>()
      val pArr = root.optJSONArray("people") ?: JSONArray()
      for (i in 0 until pArr.length()) {
        val pObj = pArr.getJSONObject(i)
        people.add(
          Person(
            id = pObj.optString("id"),
            name = pObj.optString("name"),
            phoneNumber = pObj.optString("phoneNumber"),
          )
        )
      }
      val expenses = mutableListOf<TripExpense>()
      val eArr = root.optJSONArray("expenses") ?: JSONArray()
      for (i in 0 until eArr.length()) {
        val eObj = eArr.getJSONObject(i)
        val splitSet = mutableSetOf<String>()
        val sArr = eObj.optJSONArray("splitAmongPersonIds") ?: JSONArray()
        for (j in 0 until sArr.length()) {
          splitSet.add(sArr.optString(j))
        }
        expenses.add(
          TripExpense(
            id = eObj.optString("id"),
            title = eObj.optString("title"),
            amount = eObj.optLong("amount", 0L),
            paidByPersonId = eObj.optString("paidByPersonId"),
            splitAmongPersonIds = splitSet,
            createdAtEpochMs = eObj.optLong("createdAtEpochMs", System.currentTimeMillis()),
          )
        )
      }
      TripSession(
        title = root.optString("title", "Trip Bareng"),
        people = people,
        expenses = expenses,
      )
    }.getOrDefault(TripSession())
  }

  fun saveTripSession(context: Context, session: TripSession) {
    val root = JSONObject()
    root.put("title", session.title)
    val pArr = JSONArray()
    for (p in session.people) {
      pArr.put(
        JSONObject()
          .put("id", p.id)
          .put("name", p.name)
          .put("phoneNumber", p.phoneNumber)
      )
    }
    root.put("people", pArr)
    val eArr = JSONArray()
    for (e in session.expenses) {
      val sArr = JSONArray()
      e.splitAmongPersonIds.forEach { sArr.put(it) }
      eArr.put(
        JSONObject()
          .put("id", e.id)
          .put("title", e.title)
          .put("amount", e.amount)
          .put("paidByPersonId", e.paidByPersonId)
          .put("splitAmongPersonIds", sArr)
          .put("createdAtEpochMs", e.createdAtEpochMs)
      )
    }
    root.put("expenses", eArr)
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_TRIP_SESSION, root.toString()).apply()
  }
}
