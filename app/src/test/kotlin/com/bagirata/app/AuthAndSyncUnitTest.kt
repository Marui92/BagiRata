package com.bagirata.app

import com.bagirata.app.data.AiConfig
import com.bagirata.app.data.AiProvider
import com.bagirata.app.data.AuthSession
import com.bagirata.app.data.AuthStore
import com.bagirata.app.data.AuthUser
import com.bagirata.app.data.CloudAiQuota
import com.bagirata.app.data.CloudSyncData
import com.bagirata.app.data.CloudSyncHelper
import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.BillItem
import com.bagirata.app.model.FriendCircle
import com.bagirata.app.model.FriendCircleMember
import com.bagirata.app.model.PaymentAccount
import com.bagirata.app.model.PaymentProfile
import com.bagirata.app.model.Person
import com.bagirata.app.model.TransactionRecord
import com.bagirata.app.model.TripSession
import com.bagirata.app.model.WhatsAppNarrativeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthAndSyncUnitTest {

  @Test
  fun authStore_serializesUserAndQuotaRoundtrip() {
    val user = AuthUser(id = "u-1", email = "rizky@bagirata.app", name = "Rizky", plan = "pro", dailyAiLimit = 100)
    val parsedUser = AuthStore.parseUserJson(AuthStore.serializeUser(user))
    assertEquals(user, parsedUser)

    val quota = CloudAiQuota(used = 4, limit = 30, remaining = 26, usageDate = "2026-12-31", serverAiReady = true, provider = "openrouter", model = "google/gemini-2.5-flash-lite")
    val parsedQuota = AuthStore.parseQuotaJson(AuthStore.serializeQuota(quota))
    assertEquals(quota, parsedQuota)
  }

  @Test
  fun aiConfig_cloudProviderRequiresAuthToken() {
    val loggedOutCloud = AiConfig(provider = AiProvider.CLOUD, cloudAuthToken = "")
    assertFalse(loggedOutCloud.isConfigured)

    val loggedInCloud =
      AiConfig(
        provider = AiProvider.CLOUD,
        cloudAuthToken = "jwt-token-abc",
        cloudBackendUrl = "https://bagirata-kappa.vercel.app/",
      )
    assertTrue(loggedInCloud.isConfigured)
    assertEquals("https://bagirata-kappa.vercel.app", loggedInCloud.effectiveBackendUrl)
    assertEquals(AuthSession.DEFAULT_BACKEND_URL, loggedInCloud.effectiveBackendUrl)
  }

  @Test
  fun cloudSyncHelper_mergesGuestAndCloudDataWithoutDataLoss() {
    val localTx =
      TransactionRecord(
        id = "tx-shared",
        billTitle = "Makan Siang (Updated)",
        createdAtEpochMs = 1000L,
        updatedAtEpochMs = 5000L,
        items = listOf(BillItem(id = "i1", name = "Sate", quantity = 1, totalPrice = 40000L)),
        people = listOf(Person(id = "p1", name = "Rizky", phoneNumber = "08111")),
        extras = BillExtras(),
      )
    val remoteOlderSameTx = localTx.copy(billTitle = "Makan Siang (Old)", updatedAtEpochMs = 2000L)
    val remoteOnlyTx = localTx.copy(id = "tx-remote", billTitle = "Ngopi Sore", createdAtEpochMs = 3000L, updatedAtEpochMs = 3000L)

    val local =
      CloudSyncData(
        transactionHistory = listOf(localTx),
        paymentProfile =
          PaymentProfile(
            accounts = listOf(PaymentAccount(id = "a1", provider = "BCA", accountNumber = "123456", accountHolder = "Rizky")),
            qrisImagePath = "/local/qris.jpg",
          ),
        friendCircles = listOf(FriendCircle(id = "c1", name = "Kantor", members = listOf(FriendCircleMember(id = "m1", name = "Budi", phoneNumber = "081")))),
        tripSession = TripSession(title = "Trip Lokal"),
        defaultNarrativeMode = WhatsAppNarrativeMode.RANDOM,
      )

    val remote =
      CloudSyncData(
        transactionHistory = listOf(remoteOlderSameTx, remoteOnlyTx),
        paymentProfile =
          PaymentProfile(
            accounts =
              listOf(
                PaymentAccount(id = "a1-dup", provider = "bca", accountNumber = "123456", accountHolder = "Rizky"),
                PaymentAccount(id = "a2", provider = "GoPay", accountNumber = "081234", accountHolder = "Rizky"),
              ),
          ),
        friendCircles = listOf(FriendCircle(id = "c2", name = "Kampus")),
        tripSession = TripSession(title = "Trip Cloud"),
        defaultNarrativeMode = WhatsAppNarrativeMode.HEALTH,
      )

    val roundTripRemote = CloudSyncHelper.fromJson(CloudSyncHelper.toJson(remote), localQrisPath = null)
    val merged = CloudSyncHelper.merge(local, roundTripRemote)

    assertEquals(2, merged.transactionHistory.size)
    assertEquals("Makan Siang (Updated)", merged.transactionHistory.first { it.id == "tx-shared" }.billTitle)
    assertEquals(2, merged.paymentProfile.accounts.size)
    assertEquals("/local/qris.jpg", merged.paymentProfile.qrisImagePath)
    assertEquals(2, merged.friendCircles.size)
  }
}
