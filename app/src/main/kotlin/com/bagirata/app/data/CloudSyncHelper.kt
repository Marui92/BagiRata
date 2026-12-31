package com.bagirata.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.bagirata.app.model.FriendCircle
import com.bagirata.app.model.FriendCircleMember
import com.bagirata.app.model.PaymentAccount
import com.bagirata.app.model.PaymentProfile
import com.bagirata.app.model.Person
import com.bagirata.app.model.TransactionRecord
import com.bagirata.app.model.TripExpense
import com.bagirata.app.model.TripSession
import com.bagirata.app.model.WhatsAppNarrativeMode
import java.io.ByteArrayOutputStream
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

data class CloudSyncData(
  val transactionHistory: List<TransactionRecord>,
  val paymentProfile: PaymentProfile,
  val friendCircles: List<FriendCircle>,
  val tripSession: TripSession,
  val defaultNarrativeMode: WhatsAppNarrativeMode,
  val qrisBase64: String? = null,
)

/**
 * Serializes, deserializes, and smart-merges BagiRata user data between local device storage
 * and Vercel/Neon cloud sync storage so Guest Mode data is never lost upon login.
 */
object CloudSyncHelper {

  fun toJson(data: CloudSyncData): JSONObject {
    val root = JSONObject()
    root.put("schemaVersion", 1)
    root.put("defaultNarrativeMode", data.defaultNarrativeMode.name)
    root.put("transactionHistory", JSONArray(TransactionHistoryStore.serializeList(data.transactionHistory)))

    // Payment profile (accounts + preference; local qrisImagePath stays device-local)
    val accountsArr = JSONArray()
    for (acc in data.paymentProfile.accounts) {
      accountsArr.put(
        JSONObject()
          .put("id", acc.id)
          .put("provider", acc.provider)
          .put("accountNumber", acc.accountNumber)
          .put("accountHolder", acc.accountHolder)
          .put("isEnabled", acc.isEnabled)
      )
    }
    root.put(
      "paymentProfile",
      JSONObject()
        .put("accounts", accountsArr)
        .put("includeInWhatsApp", data.paymentProfile.includeInWhatsApp)
        .apply {
          if (!data.qrisBase64.isNullOrBlank()) {
            put("qrisBase64", data.qrisBase64)
          }
        }
    )

    // Friend circles
    val circlesArr = JSONArray()
    for (circle in data.friendCircles) {
      val mArr = JSONArray()
      for (m in circle.members) {
        mArr.put(
          JSONObject()
            .put("id", m.id)
            .put("name", m.name)
            .put("phoneNumber", m.phoneNumber)
        )
      }
      circlesArr.put(
        JSONObject()
          .put("id", circle.id)
          .put("name", circle.name)
          .put("emoji", circle.emoji)
          .put("members", mArr)
      )
    }
    root.put("friendCircles", circlesArr)

    // Trip session
    val tripPeopleArr = JSONArray()
    for (p in data.tripSession.people) {
      tripPeopleArr.put(
        JSONObject()
          .put("id", p.id)
          .put("name", p.name)
          .put("phoneNumber", p.phoneNumber)
      )
    }
    val tripExpArr = JSONArray()
    for (e in data.tripSession.expenses) {
      val splitArr = JSONArray().apply { e.splitAmongPersonIds.forEach { put(it) } }
      tripExpArr.put(
        JSONObject()
          .put("id", e.id)
          .put("title", e.title)
          .put("amount", e.amount)
          .put("paidByPersonId", e.paidByPersonId)
          .put("splitAmongPersonIds", splitArr)
          .put("createdAtEpochMs", e.createdAtEpochMs)
      )
    }
    root.put(
      "tripSession",
      JSONObject()
        .put("title", data.tripSession.title)
        .put("people", tripPeopleArr)
        .put("expenses", tripExpArr)
    )

    return root
  }

  fun fromJson(root: JSONObject, localQrisPath: String?): CloudSyncData {
    val historyArr = root.optJSONArray("transactionHistory")
    val history =
      if (historyArr != null) {
        TransactionHistoryStore.deserializeList(historyArr.toString())
      } else {
        emptyList()
      }

    val ppObj = root.optJSONObject("paymentProfile")
    val accounts = mutableListOf<PaymentAccount>()
    val accArr = ppObj?.optJSONArray("accounts") ?: JSONArray()
    for (i in 0 until accArr.length()) {
      val obj = accArr.getJSONObject(i)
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
    val remoteQrisBase64 = ppObj?.optString("qrisBase64", "")?.takeIf { it.isNotBlank() && it != "null" }
    val paymentProfile =
      PaymentProfile(
        accounts = accounts,
        qrisImagePath = localQrisPath,
        includeInWhatsApp = ppObj?.optBoolean("includeInWhatsApp", true) ?: true,
      )

    val circles = mutableListOf<FriendCircle>()
    val cArr = root.optJSONArray("friendCircles") ?: JSONArray()
    for (i in 0 until cArr.length()) {
      val obj = cArr.getJSONObject(i)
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
      circles.add(
        FriendCircle(
          id = obj.optString("id"),
          name = obj.optString("name"),
          emoji = obj.optString("emoji", "👥"),
          members = members,
        )
      )
    }

    val tObj = root.optJSONObject("tripSession")
    val tripPeople = mutableListOf<Person>()
    val tpArr = tObj?.optJSONArray("people") ?: JSONArray()
    for (i in 0 until tpArr.length()) {
      val p = tpArr.getJSONObject(i)
      tripPeople.add(
        Person(
          id = p.optString("id"),
          name = p.optString("name"),
          phoneNumber = p.optString("phoneNumber"),
        )
      )
    }
    val tripExpenses = mutableListOf<TripExpense>()
    val teArr = tObj?.optJSONArray("expenses") ?: JSONArray()
    for (i in 0 until teArr.length()) {
      val e = teArr.getJSONObject(i)
      val splits = mutableSetOf<String>()
      val sArr = e.optJSONArray("splitAmongPersonIds") ?: JSONArray()
      for (j in 0 until sArr.length()) splits.add(sArr.optString(j))
      tripExpenses.add(
        TripExpense(
          id = e.optString("id"),
          title = e.optString("title"),
          amount = e.optLong("amount", 0L),
          paidByPersonId = e.optString("paidByPersonId"),
          splitAmongPersonIds = splits,
          createdAtEpochMs = e.optLong("createdAtEpochMs", System.currentTimeMillis()),
        )
      )
    }
    val tripSession =
      TripSession(
        title = tObj?.optString("title", "Trip Bareng") ?: "Trip Bareng",
        people = tripPeople,
        expenses = tripExpenses,
      )

    val mode =
      runCatching {
        WhatsAppNarrativeMode.valueOf(root.optString("defaultNarrativeMode", WhatsAppNarrativeMode.RANDOM.name))
      }.getOrDefault(WhatsAppNarrativeMode.RANDOM)

    return CloudSyncData(
      transactionHistory = history,
      paymentProfile = paymentProfile,
      friendCircles = circles,
      tripSession = tripSession,
      defaultNarrativeMode = mode,
      qrisBase64 = remoteQrisBase64,
    )
  }

  /**
   * Smart merge between local Guest data and Cloud account data (newest transaction wins by id;
   * union of accounts, circles, and trip data).
   */
  fun merge(local: CloudSyncData, remote: CloudSyncData): CloudSyncData {
    // Transactions: merge by id, keep whichever has higher updatedAtEpochMs
    val txById = LinkedHashMap<String, TransactionRecord>()
    for (rec in remote.transactionHistory) txById[rec.id] = rec
    for (rec in local.transactionHistory) {
      val existing = txById[rec.id]
      if (existing == null || rec.updatedAtEpochMs >= existing.updatedAtEpochMs) {
        txById[rec.id] = rec
      }
    }
    val mergedHistory = txById.values.sortedByDescending { it.createdAtEpochMs }.take(100)

    // Payment accounts: union by id (or provider+accountNumber)
    val mergedAccounts = mutableListOf<PaymentAccount>()
    val seenAccountKeys = mutableSetOf<String>()
    for (acc in local.paymentProfile.accounts + remote.paymentProfile.accounts) {
      val key = "${acc.provider.lowercase()}|${acc.accountNumber.trim()}"
      if (seenAccountKeys.add(key)) {
        mergedAccounts.add(acc)
      }
    }
    val mergedPaymentProfile =
      PaymentProfile(
        accounts = mergedAccounts,
        qrisImagePath = local.paymentProfile.qrisImagePath,
        includeInWhatsApp = local.paymentProfile.includeInWhatsApp,
      )

    // Friend circles: union by id (preferring local if edited)
    val circleById = LinkedHashMap<String, FriendCircle>()
    for (c in remote.friendCircles) circleById[c.id] = c
    for (c in local.friendCircles) circleById[c.id] = c

    // Trip session: pick whichever has expenses (or local if both active)
    val mergedTrip =
      when {
        local.tripSession.expenses.isNotEmpty() -> local.tripSession
        remote.tripSession.expenses.isNotEmpty() -> remote.tripSession
        local.tripSession.people.isNotEmpty() -> local.tripSession
        else -> remote.tripSession
      }

    return CloudSyncData(
      transactionHistory = mergedHistory,
      paymentProfile = mergedPaymentProfile,
      friendCircles = circleById.values.toList(),
      tripSession = mergedTrip,
      defaultNarrativeMode = local.defaultNarrativeMode,
      qrisBase64 = local.qrisBase64 ?: remote.qrisBase64,
    )
  }

  fun encodeQrisToBase64(qrisPath: String?): String? {
    if (qrisPath.isNullOrBlank()) return null
    val file = File(qrisPath)
    if (!file.exists()) return null
    return runCatching {
      val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return null
      val maxDim = 560
      val scaled =
        if (bitmap.width > maxDim || bitmap.height > maxDim) {
          val scale = maxDim.toFloat() / maxOf(bitmap.width, bitmap.height)
          Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true,
          ).also { if (it !== bitmap) bitmap.recycle() }
        } else {
          bitmap
        }
      val baos = ByteArrayOutputStream()
      scaled.compress(Bitmap.CompressFormat.JPEG, 76, baos)
      scaled.recycle()
      Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()
  }

  fun restoreQrisFromBase64(context: Context, base64: String?): String? {
    if (base64.isNullOrBlank()) return null
    return runCatching {
      val bytes = Base64.decode(base64, Base64.DEFAULT)
      if (bytes.isEmpty()) return null
      val qrisDir = File(context.filesDir, "qris").apply { mkdirs() }
      val target = File(qrisDir, "my_qris.jpg")
      target.writeBytes(bytes)
      target.absolutePath
    }.getOrNull()
  }
}
