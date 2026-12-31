package com.bagirata.app.ui

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bagirata.app.audio.GeminiOrderExtractor
import com.bagirata.app.audio.OfflineTranscriptOrderParser
import com.bagirata.app.audio.PersonNameMatcher
import com.bagirata.app.data.AiConfig
import com.bagirata.app.data.AiProvider
import com.bagirata.app.data.ApiKeyStore
import com.bagirata.app.data.AuthResponse
import com.bagirata.app.data.AuthSession
import com.bagirata.app.data.AuthStore
import com.bagirata.app.data.BagiRataBackendClient
import com.bagirata.app.data.CloudAiQuota
import com.bagirata.app.data.CloudSyncData
import com.bagirata.app.data.CloudSyncHelper
import com.bagirata.app.data.OrderBookStore
import com.bagirata.app.data.QuotaExceededException
import com.bagirata.app.data.SubscriptionOverview
import com.bagirata.app.data.TransactionHistoryStore
import com.bagirata.app.data.UserFeatureStore
import com.bagirata.app.domain.BillCalculator
import com.bagirata.app.domain.OrderBookMatcher
import com.bagirata.app.domain.TripSettlementCalculator
import com.bagirata.app.domain.WhatsAppNarrativeGenerator
import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.BillItem
import com.bagirata.app.model.BookedOrderItem
import com.bagirata.app.model.ExtractedAudioOrders
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.FriendCircle
import com.bagirata.app.model.FriendCircleMember
import com.bagirata.app.model.OrderBookSession
import com.bagirata.app.model.PaymentAccount
import com.bagirata.app.model.PaymentProfile
import com.bagirata.app.model.Person
import com.bagirata.app.model.PersonBillSummary
import com.bagirata.app.model.PersonNarrative
import com.bagirata.app.model.TransactionOverviewCalculator
import com.bagirata.app.model.TransactionOverviewSummary
import com.bagirata.app.model.TransactionRecord
import com.bagirata.app.model.TripExpense
import com.bagirata.app.model.TripSession
import com.bagirata.app.model.TripSettlementSummary
import com.bagirata.app.model.WhatsAppNarrativeMode
import com.bagirata.app.ocr.GeminiReceiptScanner
import com.bagirata.app.ocr.ReceiptOcrHelper
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainTab(val label: String) {
  HOME("Beranda"),
  HISTORY("Riwayat"),
  GROUPS("Grup"),
  PROFILE("Profil"),
}

enum class SplitStep(val title: String, val stepNumber: Int) {
  TRIP("Mode Trip", -2),
  HISTORY("Riwayat", -1),
  ORDER_BOOK("Book Pesanan", 0),
  SCAN("Scan Struk", 1),
  REVIEW_ITEMS("Cek Item", 2),
  MAPPING("Mapping WA", 3),
  SEND_WHATSAPP("Kirim WA", 4);

  companion object {
    val mainFlowSteps: List<SplitStep> = listOf(SCAN, REVIEW_ITEMS, MAPPING, SEND_WHATSAPP)
  }
}

data class BagiRataUiState(
  val selectedTab: MainTab = MainTab.HOME,
  val currentStep: SplitStep = SplitStep.SCAN,
  val billTitle: String = "Makan Bareng",
  val scannedImageUri: Uri? = null,
  val isScanning: Boolean = false,
  val scanError: String? = null,
  val items: List<BillItem> = emptyList(),
  val extras: BillExtras = BillExtras(),
  val people: List<Person> = emptyList(),
  val rawOcrLines: List<String> = emptyList(),
  // Order Book & Audio recording state
  val bookedOrders: List<BookedOrderItem> = emptyList(),
  val audioTranscripts: List<String> = emptyList(),
  val isProcessingAudio: Boolean = false,
  val audioError: String? = null,
  val isAutoMatching: Boolean = false,
  val autoMatchNotice: String? = null,
  val savedDraftSession: OrderBookSession? = null,
  // WhatsApp personalized narrative state
  val narrativeMode: WhatsAppNarrativeMode = WhatsAppNarrativeMode.RANDOM,
  val defaultNarrativeMode: WhatsAppNarrativeMode = WhatsAppNarrativeMode.RANDOM,
  val personNarratives: Map<String, PersonNarrative> = emptyMap(),
  val isGeneratingNarratives: Boolean = false,
  // Transaction History & Overview
  val activeTransactionId: String? = null,
  val transactionHistory: List<TransactionRecord> = emptyList(),
  // Payment Profile (Rekening / E-Wallet & QRIS)
  val paymentProfile: PaymentProfile = PaymentProfile(),
  // Favorite Friend Circles
  val friendCircles: List<FriendCircle> = emptyList(),
  // Multi-Payer Trip / Settlement Mode
  val tripSession: TripSession = TripSession(),
  // Authentication, Cloud Sync & AI Provider config
  val authSession: AuthSession = AuthSession(),
  val aiConfig: AiConfig = AiConfig(),
  val showAuthScreen: Boolean = true,
  val hasEnteredGuestSession: Boolean = false,
  val isAuthLoading: Boolean = false,
  val authError: String? = null,
  val isSyncing: Boolean = false,
  val syncMessage: String? = null,
  // Subscription & Pro Paywall
  val showUpgradeSheet: Boolean = false,
  val upgradeTriggerReason: String? = null,
  val subscriptionOverview: SubscriptionOverview? = null,
  val isSubscriptionLoading: Boolean = false,
  val subscriptionMessage: String? = null,
  val subscriptionError: String? = null,
  // Interactive Shared Web Bill link
  val sharedBillUrl: String? = null,
  val sharedBillCode: String? = null,
  val isCreatingSharedBill: Boolean = false,
  val sharedBillError: String? = null,
) {
  val isOnMainHub: Boolean
    get() = currentStep == SplitStep.SCAN

  val itemsSubtotal: Long
    get() = items.sumOf { it.totalPrice }

  val billGrandTotal: Long
    get() = (itemsSubtotal + extras.taxAmount + extras.serviceAmount - extras.discountAmount).coerceAtLeast(0L)

  val unassignedCount: Int
    get() = items.count { it.assignedPersonIds.isEmpty() }

  val summaries: List<PersonBillSummary>
    get() = BillCalculator.calculatePersonSummaries(items, people, extras)

  val hasActiveOrderBook: Boolean
    get() = bookedOrders.isNotEmpty()

  val peopleMissingWhatsAppCount: Int
    get() = people.count { !it.hasWhatsAppNumber }

  val sentCount: Int
    get() = people.count { it.isSent }

  val paidCount: Int
    get() = people.count { it.isPaid }

  val currentUnpaidAmount: Long
    get() = summaries.filter { !it.person.isPaid }.sumOf { it.grandTotal }

  val transactionOverview: TransactionOverviewSummary
    get() = TransactionOverviewCalculator.calculate(transactionHistory)

  val tripSummary: TripSettlementSummary
    get() = TripSettlementCalculator.calculate(tripSession.expenses, tripSession.people)
}

class BagiRataViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(BagiRataUiState())
  val uiState: StateFlow<BagiRataUiState> = _uiState.asStateFlow()

  private var hasInitialized = false
  private var lastNarrativeSignature: String? = null

  fun initDraftIfNeeded(context: Context) {
    if (hasInitialized) return
    hasInitialized = true
    val saved = OrderBookStore.loadSession(context)
    val history = TransactionHistoryStore.loadAll(context)
    val paymentProfile = UserFeatureStore.loadPaymentProfile(context)
    val circles = UserFeatureStore.loadFriendCircles(context)
    val trip = UserFeatureStore.loadTripSession(context)
    val defaultMode = UserFeatureStore.loadDefaultNarrativeMode(context)
    val authSession = AuthStore.loadSession(context)
    val aiConfig = ApiKeyStore.getAiConfig(context)

    _uiState.update {
      it.copy(
        savedDraftSession = saved,
        transactionHistory = history,
        paymentProfile = paymentProfile,
        friendCircles = circles,
        tripSession = trip,
        narrativeMode = defaultMode,
        defaultNarrativeMode = defaultMode,
        authSession = authSession,
        aiConfig = aiConfig,
        showAuthScreen = !authSession.isLoggedIn,
      )
    }

    if (authSession.isLoggedIn) {
      refreshSessionAndSync(context)
    }
  }

  // MARK: - Authentication, Cloud Sync & Server Settings

  fun openAuthScreen() {
    _uiState.update { it.copy(showAuthScreen = true, authError = null) }
  }

  fun continueAsGuest(context: Context) {
    AuthStore.markAuthPromptDismissed(context)
    _uiState.update {
      it.copy(
        showAuthScreen = false,
        hasEnteredGuestSession = true,
        authError = null,
        authSession = it.authSession.copy(hasDismissedAuthPrompt = true),
      )
    }
  }

  fun setLocalAuthError(message: String) {
    _uiState.update { it.copy(authError = message, isAuthLoading = false) }
  }

  fun loginWithEmail(context: Context, email: String, password: String) {
    _uiState.update { it.copy(isAuthLoading = true, authError = null) }
    val baseUrl = _uiState.value.authSession.effectiveBackendUrl
    viewModelScope.launch {
      BagiRataBackendClient
        .login(baseUrl, email, password)
        .onSuccess { resp -> completeLogin(context, resp) }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isAuthLoading = false,
              authError = err.localizedMessage ?: "Gagal masuk. Periksa koneksi internet dan akun Anda.",
            )
          }
        }
    }
  }

  fun registerWithEmail(context: Context, name: String, email: String, password: String) {
    _uiState.update { it.copy(isAuthLoading = true, authError = null) }
    val baseUrl = _uiState.value.authSession.effectiveBackendUrl
    viewModelScope.launch {
      BagiRataBackendClient
        .register(baseUrl, name, email, password)
        .onSuccess { resp -> completeLogin(context, resp) }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isAuthLoading = false,
              authError = err.localizedMessage ?: "Gagal mendaftar. Coba lagi.",
            )
          }
        }
    }
  }

  fun loginWithGoogleToken(context: Context, idToken: String) {
    _uiState.update { it.copy(isAuthLoading = true, authError = null) }
    val baseUrl = _uiState.value.authSession.effectiveBackendUrl
    viewModelScope.launch {
      BagiRataBackendClient
        .loginWithGoogle(baseUrl, idToken)
        .onSuccess { resp -> completeLogin(context, resp) }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isAuthLoading = false,
              authError = err.localizedMessage ?: "Gagal verifikasi Google Sign-In.",
            )
          }
        }
    }
  }

  private fun completeLogin(context: Context, response: AuthResponse) {
    AuthStore.saveLogin(context, response.token, response.user, response.quota)
    // Always default logged-in sessions to BagiRata Cloud AI so Free/Pro quota & server analytics work immediately
    ApiKeyStore.switchToCloudAi(context)
    val updatedSession = AuthStore.loadSession(context)
    val updatedAiConfig = ApiKeyStore.getAiConfig(context)
    _uiState.update {
      it.copy(
        authSession = updatedSession,
        aiConfig = updatedAiConfig,
        showAuthScreen = false,
        isAuthLoading = false,
        authError = null,
      )
    }
    syncNow(context, silent = true)
  }

  fun switchToCloudAi(context: Context) {
    ApiKeyStore.switchToCloudAi(context)
    _uiState.update { it.copy(aiConfig = ApiKeyStore.getAiConfig(context)) }
  }

  fun logout(context: Context) {
    AuthStore.clearLogin(context)
    val currentAi = ApiKeyStore.getAiConfig(context)
    if (currentAi.provider == AiProvider.CLOUD) {
      val fallbackProvider =
        when {
          currentAi.openRouterApiKey.isNotBlank() -> AiProvider.OPENROUTER
          else -> AiProvider.GEMINI
        }
      ApiKeyStore.setAiProvider(context, fallbackProvider)
    }
    _uiState.update {
      it.copy(
        authSession = AuthStore.loadSession(context),
        aiConfig = ApiKeyStore.getAiConfig(context),
        showAuthScreen = true,
        hasEnteredGuestSession = false,
        syncMessage = null,
      )
    }
  }

  fun saveAiConfig(context: Context, config: AiConfig) {
    ApiKeyStore.saveAiConfig(context, config)
    _uiState.update { it.copy(aiConfig = ApiKeyStore.getAiConfig(context)) }
  }

  fun saveServerSettings(context: Context, backendUrl: String, googleWebClientId: String) {
    AuthStore.saveBackendUrl(context, backendUrl)
    AuthStore.saveGoogleWebClientId(context, googleWebClientId)
    _uiState.update {
      it.copy(
        authSession = AuthStore.loadSession(context),
        aiConfig = ApiKeyStore.getAiConfig(context),
      )
    }
  }

  private fun updateCloudQuota(context: Context, quota: CloudAiQuota) {
    AuthStore.saveQuota(context, quota)
    _uiState.update { it.copy(authSession = it.authSession.copy(quota = quota)) }
  }

  // MARK: - Subscription & BagiRata Pro Upgrade

  fun openUpgradeSheet(context: Context, triggerReason: String? = null) {
    val session = AuthStore.loadSession(context)
    if (!session.isLoggedIn) {
      openAuthScreen()
      return
    }
    _uiState.update {
      it.copy(
        showUpgradeSheet = true,
        upgradeTriggerReason = triggerReason,
        subscriptionMessage = null,
        subscriptionError = null,
      )
    }
    refreshSubscriptionOverview(context)
  }

  fun dismissUpgradeSheet() {
    _uiState.update {
      it.copy(
        showUpgradeSheet = false,
        upgradeTriggerReason = null,
        subscriptionMessage = null,
        subscriptionError = null,
      )
    }
  }

  fun openAdvancedByokFromUpgrade() {
    _uiState.update {
      it.copy(
        showUpgradeSheet = false,
        selectedTab = MainTab.PROFILE,
        currentStep = SplitStep.SCAN,
      )
    }
  }

  fun refreshSubscriptionOverview(context: Context) {
    val session = AuthStore.loadSession(context)
    if (!session.isLoggedIn) return
    _uiState.update { it.copy(isSubscriptionLoading = true) }
    viewModelScope.launch {
      BagiRataBackendClient
        .fetchSubscription(session.effectiveBackendUrl, session.token)
        .onSuccess { overview ->
          AuthStore.saveLogin(context, session.token, overview.user, overview.quota)
          _uiState.update {
            it.copy(
              isSubscriptionLoading = false,
              subscriptionOverview = overview,
              authSession = AuthStore.loadSession(context),
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSubscriptionLoading = false,
              subscriptionError = err.localizedMessage ?: "Gagal memuat info langganan.",
            )
          }
        }
    }
  }

  fun claimProTrial(context: Context) {
    val session = AuthStore.loadSession(context)
    if (!session.isLoggedIn) return
    _uiState.update { it.copy(isSubscriptionLoading = true, subscriptionMessage = null, subscriptionError = null) }
    viewModelScope.launch {
      BagiRataBackendClient
        .claimProTrial(session.effectiveBackendUrl, session.token)
        .onSuccess { res ->
          AuthStore.saveLogin(context, session.token, res.overview.user, res.overview.quota)
          _uiState.update {
            it.copy(
              isSubscriptionLoading = false,
              subscriptionOverview = res.overview,
              authSession = AuthStore.loadSession(context),
              upgradeTriggerReason = null,
              subscriptionMessage = res.message,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSubscriptionLoading = false,
              subscriptionError = err.localizedMessage ?: "Gagal mengaktifkan uji coba Pro.",
            )
          }
        }
    }
  }

  fun redeemProVoucher(context: Context, voucherCode: String) {
    val session = AuthStore.loadSession(context)
    if (!session.isLoggedIn) return
    _uiState.update { it.copy(isSubscriptionLoading = true, subscriptionMessage = null, subscriptionError = null) }
    viewModelScope.launch {
      BagiRataBackendClient
        .redeemProVoucher(session.effectiveBackendUrl, session.token, voucherCode)
        .onSuccess { res ->
          AuthStore.saveLogin(context, session.token, res.overview.user, res.overview.quota)
          _uiState.update {
            it.copy(
              isSubscriptionLoading = false,
              subscriptionOverview = res.overview,
              authSession = AuthStore.loadSession(context),
              upgradeTriggerReason = null,
              subscriptionMessage = res.message,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSubscriptionLoading = false,
              subscriptionError = err.localizedMessage ?: "Voucher tidak valid.",
            )
          }
        }
    }
  }

  fun requestProUpgrade(context: Context, planCode: String) {
    val session = AuthStore.loadSession(context)
    if (!session.isLoggedIn) return
    _uiState.update { it.copy(isSubscriptionLoading = true, subscriptionMessage = null, subscriptionError = null) }
    viewModelScope.launch {
      BagiRataBackendClient
        .requestProUpgrade(session.effectiveBackendUrl, session.token, planCode)
        .onSuccess { res ->
          _uiState.update {
            it.copy(
              isSubscriptionLoading = false,
              subscriptionOverview = res.overview,
              subscriptionMessage = res.message,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSubscriptionLoading = false,
              subscriptionError = err.localizedMessage ?: "Gagal mengajukan upgrade.",
            )
          }
        }
    }
  }

  fun cancelProSubscription(context: Context) {
    val session = AuthStore.loadSession(context)
    if (!session.isLoggedIn) return
    _uiState.update { it.copy(isSubscriptionLoading = true, subscriptionMessage = null, subscriptionError = null) }
    viewModelScope.launch {
      BagiRataBackendClient
        .cancelProSubscription(session.effectiveBackendUrl, session.token)
        .onSuccess { res ->
          AuthStore.saveLogin(context, session.token, res.overview.user, res.overview.quota)
          _uiState.update {
            it.copy(
              isSubscriptionLoading = false,
              subscriptionOverview = res.overview,
              authSession = AuthStore.loadSession(context),
              subscriptionMessage = res.message,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSubscriptionLoading = false,
              subscriptionError = err.localizedMessage ?: "Gagal membatalkan langganan.",
            )
          }
        }
    }
  }

  private fun handleQuotaExceeded(context: Context, err: QuotaExceededException) {
    err.quota?.let { updateCloudQuota(context, it) }
    openUpgradeSheet(
      context = context,
      triggerReason = err.message ?: "Kuota AI harian Anda sudah habis. Upgrade ke BagiRata Pro untuk lanjut tanpa batas!",
    )
  }

  // MARK: - Account Management (Edit Profile / Change Password / Delete Account)

  fun updateAccountProfile(
    context: Context,
    name: String,
    currentPassword: String?,
    newPassword: String?,
    onResult: (success: Boolean, message: String) -> Unit,
  ) {
    val session = AuthStore.loadSession(context)
    if (!session.isLoggedIn) {
      onResult(false, "Silakan login terlebih dulu.")
      return
    }
    viewModelScope.launch {
      BagiRataBackendClient
        .updateProfile(
          baseUrl = session.effectiveBackendUrl,
          token = session.token,
          name = name,
          currentPassword = currentPassword,
          newPassword = newPassword,
        )
        .onSuccess { (updatedUser, msg) ->
          AuthStore.saveLogin(context, session.token, updatedUser, session.quota)
          _uiState.update { it.copy(authSession = AuthStore.loadSession(context)) }
          onResult(true, msg)
        }
        .onFailure { err ->
          onResult(false, err.localizedMessage ?: "Gagal memperbarui profil.")
        }
    }
  }

  fun deleteAccount(
    context: Context,
    onResult: (success: Boolean, message: String) -> Unit,
  ) {
    val session = AuthStore.loadSession(context)
    if (!session.isLoggedIn) {
      onResult(false, "Akun tidak ditemukan.")
      return
    }
    viewModelScope.launch {
      BagiRataBackendClient
        .deleteAccount(session.effectiveBackendUrl, session.token)
        .onSuccess { msg ->
          logout(context)
          onResult(true, msg)
        }
        .onFailure { err ->
          onResult(false, err.localizedMessage ?: "Gagal menghapus akun.")
        }
    }
  }

  // MARK: - Interactive Web Bill Share Link

  fun createOrUpdateSharedBill(context: Context) {
    val state = _uiState.value
    val summaries = state.summaries
    if (summaries.isEmpty()) return

    _uiState.update { it.copy(isCreatingSharedBill = true, sharedBillError = null) }

    viewModelScope.launch {
      val session = AuthStore.loadSession(context)
      val payload =
        withContext(Dispatchers.IO) {
          val peopleArr = org.json.JSONArray()
          for (s in summaries) {
            val itemsArr = org.json.JSONArray()
            for (share in s.items) {
              itemsArr.put(
                org.json.JSONObject()
                  .put("name", share.item.name)
                  .put("quantity", share.item.quantity)
                  .put("splitCount", share.splitCount)
                  .put("amount", share.shareAmount)
              )
            }
            val narrative =
              if (state.narrativeMode != WhatsAppNarrativeMode.OFF) state.personNarratives[s.person.id]?.text
              else null
            peopleArr.put(
              org.json.JSONObject()
                .put("id", s.person.id)
                .put("name", s.person.name)
                .put("isPaid", s.person.isPaid)
                .put("subtotal", s.subtotal)
                .put("taxShare", s.taxShare)
                .put("serviceShare", s.serviceShare)
                .put("discountShare", s.discountShare)
                .put("grandTotal", s.grandTotal)
                .put("items", itemsArr)
                .apply {
                  if (!narrative.isNullOrBlank()) put("narrative", narrative)
                }
            )
          }

          val accArr = org.json.JSONArray()
          if (state.paymentProfile.includeInWhatsApp) {
            for (acc in state.paymentProfile.activeAccounts) {
              accArr.put(
                org.json.JSONObject()
                  .put("provider", acc.provider)
                  .put("accountNumber", acc.accountNumber)
                  .put("accountHolder", acc.accountHolder)
              )
            }
          }

          val qrisBase64 =
            if (state.paymentProfile.includeInWhatsApp) {
              CloudSyncHelper.encodeQrisToBase64(state.paymentProfile.qrisImagePath)
            } else {
              null
            }

          org.json.JSONObject()
            .put("grandTotal", state.billGrandTotal)
            .put("subtotal", state.itemsSubtotal)
            .put("taxAmount", state.extras.taxAmount)
            .put("serviceAmount", state.extras.serviceAmount)
            .put("discountAmount", state.extras.discountAmount)
            .put("people", peopleArr)
            .put("paymentAccounts", accArr)
            .apply {
              if (!qrisBase64.isNullOrBlank()) put("qrisBase64", qrisBase64)
            }
        }

      BagiRataBackendClient
        .createSharedBill(
          baseUrl = session.effectiveBackendUrl,
          token = if (session.isLoggedIn) session.token else null,
          existingCode = state.sharedBillCode,
          billTitle = state.billTitle,
          payload = payload,
        )
        .onSuccess { res ->
          _uiState.update {
            it.copy(
              isCreatingSharedBill = false,
              sharedBillCode = res.code,
              sharedBillUrl = res.url,
              sharedBillError = null,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isCreatingSharedBill = false,
              sharedBillError = err.localizedMessage ?: "Gagal membuat link tagihan web.",
            )
          }
        }
    }
  }

  private fun refreshSessionAndSync(context: Context) {
    val session = AuthStore.loadSession(context)
    if (!session.isLoggedIn) return
    viewModelScope.launch {
      BagiRataBackendClient
        .fetchMe(session.effectiveBackendUrl, session.token)
        .onSuccess { (user, quota) ->
          AuthStore.saveLogin(context, session.token, user, quota)
          _uiState.update {
            it.copy(
              authSession = AuthStore.loadSession(context),
              aiConfig = ApiKeyStore.getAiConfig(context),
            )
          }
          syncNow(context, silent = true)
        }
    }
  }

  fun syncNow(context: Context, silent: Boolean = false) {
    val session = AuthStore.loadSession(context)
    if (!session.isLoggedIn) {
      if (!silent) {
        _uiState.update { it.copy(syncMessage = "Masuk ke akun dulu untuk menyinkronkan data ke Cloud.") }
      }
      return
    }
    _uiState.update { it.copy(isSyncing = true, syncMessage = if (silent) it.syncMessage else null) }

    viewModelScope.launch {
      val state = _uiState.value
      val localQrisBase64 = withContext(Dispatchers.IO) { CloudSyncHelper.encodeQrisToBase64(state.paymentProfile.qrisImagePath) }
      val localData =
        CloudSyncData(
          transactionHistory = state.transactionHistory,
          paymentProfile = state.paymentProfile,
          friendCircles = state.friendCircles,
          tripSession = state.tripSession,
          defaultNarrativeMode = state.defaultNarrativeMode,
          qrisBase64 = localQrisBase64,
        )

      val pullResult = BagiRataBackendClient.pullSync(session.effectiveBackendUrl, session.token)
      if (pullResult.isFailure) {
        _uiState.update {
          it.copy(
            isSyncing = false,
            syncMessage = if (silent) null else "Sync gagal: ${pullResult.exceptionOrNull()?.localizedMessage ?: "cek koneksi"}",
          )
        }
        return@launch
      }

      val remotePayload = pullResult.getOrNull()?.payload
      val rawMerged =
        if (remotePayload != null) {
          val remoteData = CloudSyncHelper.fromJson(remotePayload, localData.paymentProfile.qrisImagePath)
          CloudSyncHelper.merge(localData, remoteData)
        } else {
          localData
        }

      // Restore QRIS image locally if missing on this device but present in cloud backup
      val restoredQrisPath =
        if (rawMerged.paymentProfile.qrisImagePath.isNullOrBlank() && !rawMerged.qrisBase64.isNullOrBlank()) {
          withContext(Dispatchers.IO) { CloudSyncHelper.restoreQrisFromBase64(context, rawMerged.qrisBase64) }
        } else {
          rawMerged.paymentProfile.qrisImagePath
        }
      val merged =
        rawMerged.copy(
          paymentProfile = rawMerged.paymentProfile.copy(qrisImagePath = restoredQrisPath)
        )

      // Persist merged result locally
      TransactionHistoryStore.saveAll(context, merged.transactionHistory)
      UserFeatureStore.savePaymentProfile(context, merged.paymentProfile)
      UserFeatureStore.saveFriendCircles(context, merged.friendCircles)
      UserFeatureStore.saveTripSession(context, merged.tripSession)
      UserFeatureStore.saveDefaultNarrativeMode(context, merged.defaultNarrativeMode)

      // Push merged snapshot to cloud
      val pushResult =
        BagiRataBackendClient.pushSync(
          baseUrl = session.effectiveBackendUrl,
          token = session.token,
          payload = CloudSyncHelper.toJson(merged),
        )

      pushResult
        .onSuccess { updatedAt ->
          AuthStore.saveLastSyncedAt(context, updatedAt)
          _uiState.update {
            it.copy(
              isSyncing = false,
              transactionHistory = merged.transactionHistory,
              paymentProfile = merged.paymentProfile,
              friendCircles = merged.friendCircles,
              tripSession = merged.tripSession,
              defaultNarrativeMode = merged.defaultNarrativeMode,
              authSession = AuthStore.loadSession(context),
              syncMessage = if (silent) null else "Data berhasil disinkronkan ke Cloud",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSyncing = false,
              transactionHistory = merged.transactionHistory,
              paymentProfile = merged.paymentProfile,
              friendCircles = merged.friendCircles,
              tripSession = merged.tripSession,
              defaultNarrativeMode = merged.defaultNarrativeMode,
              syncMessage = if (silent) null else "Gagal upload sync: ${err.localizedMessage ?: "coba lagi"}",
            )
          }
        }
    }
  }

  private fun pushSyncInBackground(context: Context) {
    val session = AuthStore.loadSession(context)
    if (!session.isLoggedIn) return
    val state = _uiState.value
    viewModelScope.launch {
      val qrisBase64 = withContext(Dispatchers.IO) { CloudSyncHelper.encodeQrisToBase64(state.paymentProfile.qrisImagePath) }
      val snapshot =
        CloudSyncData(
          transactionHistory = state.transactionHistory,
          paymentProfile = state.paymentProfile,
          friendCircles = state.friendCircles,
          tripSession = state.tripSession,
          defaultNarrativeMode = state.defaultNarrativeMode,
          qrisBase64 = qrisBase64,
        )
      BagiRataBackendClient
        .pushSync(session.effectiveBackendUrl, session.token, CloudSyncHelper.toJson(snapshot))
        .onSuccess { updatedAt ->
          AuthStore.saveLastSyncedAt(context, updatedAt)
          _uiState.update { it.copy(authSession = AuthStore.loadSession(context)) }
        }
    }
  }

  // MARK: - Navigation & Tabs

  fun selectTab(tab: MainTab) {
    _uiState.update {
      it.copy(
        selectedTab = tab,
        currentStep = SplitStep.SCAN,
        scanError = null,
        audioError = null,
      )
    }
  }

  fun goToStep(step: SplitStep) {
    _uiState.update { it.copy(currentStep = step, scanError = null, audioError = null) }
  }

  fun openHistoryTab() {
    selectTab(MainTab.HISTORY)
  }

  fun openTripScreen() {
    _uiState.update { it.copy(currentStep = SplitStep.TRIP, scanError = null) }
  }

  fun openOrderBook(context: Context) {
    val state = _uiState.value
    if (!state.hasActiveOrderBook && state.people.isEmpty() && state.savedDraftSession != null) {
      resumeSavedOrderBook()
      return
    }
    _uiState.update { it.copy(currentStep = SplitStep.ORDER_BOOK, audioError = null) }
    persistOrderBook(context)
  }

  fun resumeSavedOrderBook() {
    val saved = _uiState.value.savedDraftSession ?: return
    _uiState.update {
      it.copy(
        billTitle = saved.billTitle,
        people = saved.people,
        bookedOrders = saved.bookedOrders,
        audioTranscripts = saved.transcriptNotes,
        savedDraftSession = null,
        currentStep = SplitStep.ORDER_BOOK,
        audioError = null,
      )
    }
  }

  fun discardOrderBook(context: Context) {
    OrderBookStore.clearSession(context)
    _uiState.update {
      it.copy(
        bookedOrders = emptyList(),
        audioTranscripts = emptyList(),
        audioError = null,
        autoMatchNotice = null,
        savedDraftSession = null,
        currentStep = if (it.currentStep == SplitStep.ORDER_BOOK) SplitStep.SCAN else it.currentStep,
      )
    }
  }

  fun updateBillTitle(title: String, context: Context? = null) {
    _uiState.update { it.copy(billTitle = title) }
    if (context != null && _uiState.value.hasActiveOrderBook) {
      persistOrderBook(context)
    }
  }

  // MARK: - Payment Profile (Rekening / E-Wallet & QRIS)

  fun addPaymentAccount(context: Context, provider: String, accountNumber: String, accountHolder: String) {
    val cleanProv = provider.trim()
    val cleanNum = accountNumber.trim()
    if (cleanProv.isBlank() || cleanNum.isBlank()) return
    val newAcc =
      PaymentAccount(
        provider = cleanProv,
        accountNumber = cleanNum,
        accountHolder = accountHolder.trim(),
        isEnabled = true,
      )
    val updated = _uiState.value.paymentProfile.copy(accounts = _uiState.value.paymentProfile.accounts + newAcc)
    UserFeatureStore.savePaymentProfile(context, updated)
    _uiState.update { it.copy(paymentProfile = updated) }
    pushSyncInBackground(context)
  }

  fun togglePaymentAccount(context: Context, accountId: String) {
    val updatedAccounts =
      _uiState.value.paymentProfile.accounts.map { acc ->
        if (acc.id == accountId) acc.copy(isEnabled = !acc.isEnabled) else acc
      }
    val updated = _uiState.value.paymentProfile.copy(accounts = updatedAccounts)
    UserFeatureStore.savePaymentProfile(context, updated)
    _uiState.update { it.copy(paymentProfile = updated) }
    pushSyncInBackground(context)
  }

  fun deletePaymentAccount(context: Context, accountId: String) {
    val updatedAccounts = _uiState.value.paymentProfile.accounts.filterNot { it.id == accountId }
    val updated = _uiState.value.paymentProfile.copy(accounts = updatedAccounts)
    UserFeatureStore.savePaymentProfile(context, updated)
    _uiState.update { it.copy(paymentProfile = updated) }
    pushSyncInBackground(context)
  }

  fun setIncludePaymentInWhatsApp(context: Context, include: Boolean) {
    val updated = _uiState.value.paymentProfile.copy(includeInWhatsApp = include)
    UserFeatureStore.savePaymentProfile(context, updated)
    _uiState.update { it.copy(paymentProfile = updated) }
    pushSyncInBackground(context)
  }

  fun saveQrisImage(context: Context, sourceUri: Uri) {
    viewModelScope.launch {
      val savedPath =
        withContext(Dispatchers.IO) {
          runCatching {
            val qrisDir = File(context.filesDir, "qris").apply { mkdirs() }
            val target = File(qrisDir, "my_qris.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
              target.outputStream().use { output -> input.copyTo(output) }
            }
            target.absolutePath
          }.getOrNull()
        }
      if (savedPath != null) {
        val updated = _uiState.value.paymentProfile.copy(qrisImagePath = savedPath)
        UserFeatureStore.savePaymentProfile(context, updated)
        _uiState.update { it.copy(paymentProfile = updated) }
        pushSyncInBackground(context)
      }
    }
  }

  fun clearQrisImage(context: Context) {
    _uiState.value.paymentProfile.qrisImagePath?.let { path ->
      runCatching { File(path).delete() }
    }
    val updated = _uiState.value.paymentProfile.copy(qrisImagePath = null)
    UserFeatureStore.savePaymentProfile(context, updated)
    _uiState.update { it.copy(paymentProfile = updated) }
    pushSyncInBackground(context)
  }

  fun getShareableQrisUri(context: Context): Uri? {
    val path = _uiState.value.paymentProfile.qrisImagePath ?: return null
    val srcFile = File(path)
    if (!srcFile.exists()) return null
    return runCatching {
      val imagesDir = File(context.cacheDir, "images").apply { mkdirs() }
      val shareFile = File(imagesDir, "bagirata_qris.jpg")
      srcFile.copyTo(shareFile, overwrite = true)
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareFile)
    }.getOrNull()
  }

  fun setDefaultNarrativeMode(context: Context, mode: WhatsAppNarrativeMode) {
    UserFeatureStore.saveDefaultNarrativeMode(context, mode)
    _uiState.update { it.copy(defaultNarrativeMode = mode, narrativeMode = mode) }
    pushSyncInBackground(context)
  }

  // MARK: - Favorite Friend Circles

  fun createFriendCircle(context: Context, name: String, emoji: String = "👥") {
    val clean = name.trim()
    if (clean.isBlank()) return
    val circle = FriendCircle(name = clean, emoji = emoji.ifBlank { "👥" })
    val updated = listOf(circle) + _uiState.value.friendCircles
    UserFeatureStore.saveFriendCircles(context, updated)
    _uiState.update { it.copy(friendCircles = updated) }
    pushSyncInBackground(context)
  }

  fun deleteFriendCircle(context: Context, circleId: String) {
    val updated = _uiState.value.friendCircles.filterNot { it.id == circleId }
    UserFeatureStore.saveFriendCircles(context, updated)
    _uiState.update { it.copy(friendCircles = updated) }
    pushSyncInBackground(context)
  }

  fun addMemberToCircle(context: Context, circleId: String, name: String, phoneNumber: String) {
    val cleanName = name.trim()
    val normPhone = Formatters.normalizeWhatsAppNumber(phoneNumber)
    if (cleanName.isBlank() || normPhone.isBlank()) return
    val updated =
      _uiState.value.friendCircles.map { circle ->
        if (circle.id == circleId) {
          val exists = circle.members.any { Formatters.normalizeWhatsAppNumber(it.phoneNumber) == normPhone }
          if (exists) circle
          else circle.copy(members = circle.members + FriendCircleMember(name = cleanName, phoneNumber = phoneNumber.trim()))
        } else {
          circle
        }
      }
    UserFeatureStore.saveFriendCircles(context, updated)
    _uiState.update { it.copy(friendCircles = updated) }
    pushSyncInBackground(context)
  }

  fun removeMemberFromCircle(context: Context, circleId: String, memberId: String) {
    val updated =
      _uiState.value.friendCircles.map { circle ->
        if (circle.id == circleId) {
          circle.copy(members = circle.members.filterNot { it.id == memberId })
        } else {
          circle
        }
      }
    UserFeatureStore.saveFriendCircles(context, updated)
    _uiState.update { it.copy(friendCircles = updated) }
    pushSyncInBackground(context)
  }

  fun applyCircleToCurrentBill(circle: FriendCircle, context: Context) {
    for (member in circle.members) {
      addPerson(member.name, member.phoneNumber, context)
    }
  }

  // MARK: - Multi-Payer Trip / Settlement Mode

  fun updateTripTitle(context: Context, title: String) {
    val updated = _uiState.value.tripSession.copy(title = title)
    UserFeatureStore.saveTripSession(context, updated)
    _uiState.update { it.copy(tripSession = updated) }
  }

  fun addTripPerson(context: Context, name: String, phoneNumber: String) {
    val cleanName = name.trim()
    if (cleanName.isBlank()) return
    val norm = Formatters.normalizeWhatsAppNumber(phoneNumber)
    val current = _uiState.value.tripSession.people
    val duplicate =
      if (norm.isNotBlank()) current.any { Formatters.normalizeWhatsAppNumber(it.phoneNumber) == norm }
      else current.any { it.name.equals(cleanName, ignoreCase = true) }
    if (duplicate) return

    val updated = _uiState.value.tripSession.copy(people = current + Person(name = cleanName, phoneNumber = phoneNumber.trim()))
    UserFeatureStore.saveTripSession(context, updated)
    _uiState.update { it.copy(tripSession = updated) }
  }

  fun applyCircleToTrip(circle: FriendCircle, context: Context) {
    for (m in circle.members) {
      addTripPerson(context, m.name, m.phoneNumber)
    }
  }

  fun removeTripPerson(context: Context, personId: String) {
    val current = _uiState.value.tripSession
    val updatedPeople = current.people.filterNot { it.id == personId }
    val updatedExpenses =
      current.expenses
        .filterNot { it.paidByPersonId == personId }
        .map { exp -> exp.copy(splitAmongPersonIds = exp.splitAmongPersonIds - personId) }
        .filter { it.splitAmongPersonIds.isNotEmpty() }
    val updated = current.copy(people = updatedPeople, expenses = updatedExpenses)
    UserFeatureStore.saveTripSession(context, updated)
    _uiState.update { it.copy(tripSession = updated) }
  }

  fun addTripExpense(
    context: Context,
    title: String,
    amount: Long,
    paidByPersonId: String,
    splitAmongPersonIds: Set<String>,
  ) {
    if (title.isBlank() || amount <= 0L || splitAmongPersonIds.isEmpty()) return
    val exp =
      TripExpense(
        title = title.trim(),
        amount = amount,
        paidByPersonId = paidByPersonId,
        splitAmongPersonIds = splitAmongPersonIds,
      )
    val updated = _uiState.value.tripSession.copy(expenses = listOf(exp) + _uiState.value.tripSession.expenses)
    UserFeatureStore.saveTripSession(context, updated)
    _uiState.update { it.copy(tripSession = updated) }
  }

  fun deleteTripExpense(context: Context, expenseId: String) {
    val updated = _uiState.value.tripSession.copy(expenses = _uiState.value.tripSession.expenses.filterNot { it.id == expenseId })
    UserFeatureStore.saveTripSession(context, updated)
    _uiState.update { it.copy(tripSession = updated) }
  }

  fun loadDemoTrip(context: Context) {
    val budi = Person(name = "Budi", phoneNumber = "081234567890")
    val ani = Person(name = "Ani", phoneNumber = "081298765432")
    val reza = Person(name = "Reza", phoneNumber = "081355566677")
    val allIds = setOf(budi.id, ani.id, reza.id)
    val demo =
      TripSession(
        title = "Roadtrip Bandung",
        people = listOf(budi, ani, reza),
        expenses =
          listOf(
            TripExpense(title = "Makan Siang Sate Pak Manto", amount = 300000L, paidByPersonId = budi.id, splitAmongPersonIds = allIds),
            TripExpense(title = "Kopi & Dessert", amount = 90000L, paidByPersonId = ani.id, splitAmongPersonIds = allIds),
            TripExpense(title = "Tol & Parkir", amount = 60000L, paidByPersonId = reza.id, splitAmongPersonIds = allIds),
          ),
      )
    UserFeatureStore.saveTripSession(context, demo)
    _uiState.update { it.copy(tripSession = demo) }
  }

  fun resetTrip(context: Context) {
    val empty = TripSession()
    UserFeatureStore.saveTripSession(context, empty)
    _uiState.update { it.copy(tripSession = empty) }
  }

  // MARK: - Transaction History & Paid Status

  fun proceedToSendWhatsApp(context: Context) {
    saveCurrentTransactionToHistory(context)
    // Order Book has now been consumed into a saved transaction — clear it so it doesn't linger on Home
    OrderBookStore.clearSession(context)
    _uiState.update {
      it.copy(
        currentStep = SplitStep.SEND_WHATSAPP,
        scanError = null,
        bookedOrders = emptyList(),
        audioTranscripts = emptyList(),
        savedDraftSession = null,
        autoMatchNotice = null,
      )
    }
  }

  fun openTransactionFromHistory(record: TransactionRecord) {
    lastNarrativeSignature = null
    _uiState.update { state ->
      state.copy(
        activeTransactionId = record.id,
        billTitle = record.billTitle,
        items = record.items,
        people = record.people,
        extras = record.extras,
        scannedImageUri = null,
        personNarratives = emptyMap(),
        sharedBillUrl = null,
        sharedBillCode = null,
        sharedBillError = null,
        currentStep = SplitStep.SEND_WHATSAPP,
      )
    }
  }

  fun deleteTransactionFromHistory(context: Context, transactionId: String) {
    val updated = TransactionHistoryStore.delete(context, transactionId)
    _uiState.update { state ->
      state.copy(
        transactionHistory = updated,
        activeTransactionId = if (state.activeTransactionId == transactionId) null else state.activeTransactionId,
      )
    }
  }

  fun clearAllHistory(context: Context) {
    TransactionHistoryStore.clearAll(context)
    _uiState.update { it.copy(transactionHistory = emptyList(), activeTransactionId = null) }
  }

  private fun saveCurrentTransactionToHistory(context: Context) {
    val state = _uiState.value
    if (state.items.isEmpty() || state.people.isEmpty()) return
    val txId = state.activeTransactionId ?: UUID.randomUUID().toString()
    val now = System.currentTimeMillis()
    val record =
      TransactionRecord(
        id = txId,
        billTitle = state.billTitle.ifBlank { "Split Bill BagiRata" },
        createdAtEpochMs = now,
        updatedAtEpochMs = now,
        items = state.items,
        people = state.people,
        extras = state.extras,
      )
    val updatedHistory = TransactionHistoryStore.upsert(context, record)
    _uiState.update {
      it.copy(
        activeTransactionId = txId,
        transactionHistory = updatedHistory,
      )
    }
    pushSyncInBackground(context)
  }

  // MARK: - Order Book & Audio Processing

  fun processRecordedAudio(context: Context, audioFile: File) {
    val aiConfig = ApiKeyStore.getAiConfig(context)
    if (!aiConfig.isConfigured) {
      audioFile.delete()
      _uiState.update {
        it.copy(
          isProcessingAudio = false,
          audioError = "API Key AI (Gemini / OpenRouter) belum diatur. Atur di tab Profil untuk analisis rekaman audio AI, atau gunakan mode suara offline.",
        )
      }
      return
    }

    _uiState.update { it.copy(isProcessingAudio = true, audioError = null) }

    viewModelScope.launch {
      val knownNames = _uiState.value.people.map { it.name }
      val result =
        GeminiOrderExtractor.extractOrdersFromAudio(
          audioFile = audioFile,
          knownPersonNames = knownNames,
          aiConfig = aiConfig,
          onQuotaUpdated = { quota -> updateCloudQuota(context, quota) },
        )
      audioFile.delete()

      result
        .onSuccess { extracted -> mergeExtractedOrders(context, extracted) }
        .onFailure { err ->
          if (err is QuotaExceededException) {
            _uiState.update { it.copy(isProcessingAudio = false, audioError = err.message) }
            handleQuotaExceeded(context, err)
          } else {
            _uiState.update {
              it.copy(
                isProcessingAudio = false,
                audioError = "Gagal menganalisis audio: ${err.localizedMessage ?: "Coba rekam ulang"}",
              )
            }
          }
        }
    }
  }

  fun processOfflineTranscript(context: Context, transcript: String) {
    val knownNames = _uiState.value.people.map { it.name }
    val extracted = OfflineTranscriptOrderParser.parse(transcript, knownNames)
    mergeExtractedOrders(context, extracted)
  }

  private fun mergeExtractedOrders(context: Context, extracted: ExtractedAudioOrders) {
    _uiState.update { state ->
      val updatedPeople = state.people.toMutableList()
      val newBooked = mutableListOf<BookedOrderItem>()

      for (entry in extracted.orders) {
        val resolvedIds = mutableSetOf<String>()
        for (spokenName in entry.personNames) {
          val clean = PersonNameMatcher.cleanSpokenName(spokenName)
          if (clean.isBlank()) continue
          val existing = PersonNameMatcher.findBestMatch(clean, updatedPeople) { it.name }
          if (existing != null) {
            resolvedIds.add(existing.id)
          } else {
            val tempPerson = Person(name = clean, phoneNumber = "")
            updatedPeople.add(tempPerson)
            resolvedIds.add(tempPerson.id)
          }
        }

        newBooked.add(
          BookedOrderItem(
            name = entry.itemName,
            quantity = entry.quantity.coerceAtLeast(1),
            personIds = resolvedIds,
            isShared = entry.isShared || resolvedIds.size > 1,
          )
        )
      }

      val updatedTranscripts =
        if (extracted.transcript.isNotBlank()) state.audioTranscripts + extracted.transcript
        else state.audioTranscripts

      state.copy(
        isProcessingAudio = false,
        people = updatedPeople,
        bookedOrders = state.bookedOrders + newBooked,
        audioTranscripts = updatedTranscripts,
        audioError =
          if (newBooked.isEmpty()) {
            "Audio terbaca, tetapi pesanan belum terdeteksi. Silakan rekam ulang lebih jelas atau tambah manual."
          } else {
            null
          },
      )
    }
    persistOrderBook(context)
  }

  fun addBookedOrder(context: Context, name: String, quantity: Int, personIds: Set<String>, isShared: Boolean) {
    val clean = name.trim()
    if (clean.isBlank()) return
    val order = BookedOrderItem(name = clean, quantity = quantity.coerceAtLeast(1), personIds = personIds, isShared = isShared || personIds.size > 1)
    _uiState.update { it.copy(bookedOrders = it.bookedOrders + order) }
    persistOrderBook(context)
  }

  fun updateBookedOrder(context: Context, id: String, name: String, quantity: Int, personIds: Set<String>, isShared: Boolean) {
    val clean = name.trim()
    if (clean.isBlank()) return
    _uiState.update { state ->
      state.copy(
        bookedOrders =
          state.bookedOrders.map { order ->
            if (order.id == id) order.copy(name = clean, quantity = quantity.coerceAtLeast(1), personIds = personIds, isShared = isShared || personIds.size > 1)
            else order
          }
      )
    }
    persistOrderBook(context)
  }

  fun deleteBookedOrder(context: Context, id: String) {
    _uiState.update { state -> state.copy(bookedOrders = state.bookedOrders.filterNot { it.id == id }) }
    persistOrderBook(context)
  }

  fun toggleBookedOrderPerson(context: Context, orderId: String, personId: String) {
    _uiState.update { state ->
      state.copy(
        bookedOrders =
          state.bookedOrders.map { order ->
            if (order.id == orderId) {
              val updated = if (personId in order.personIds) order.personIds - personId else order.personIds + personId
              order.copy(personIds = updated, isShared = updated.size > 1)
            } else {
              order
            }
          }
      )
    }
    persistOrderBook(context)
  }

  fun loadDemoOrderBook(context: Context) {
    val budi = Person(name = "Budi", phoneNumber = "081234567890")
    val ani = Person(name = "Ani", phoneNumber = "081298765432")
    val reza = Person(name = "Reza", phoneNumber = "")

    val demoBooked =
      listOf(
        BookedOrderItem(name = "Nasi Goreng Spesial", quantity = 1, personIds = setOf(budi.id), isShared = false),
        BookedOrderItem(name = "Nasi Goreng Spesial", quantity = 1, personIds = setOf(reza.id), isShared = false),
        BookedOrderItem(name = "Ayam Bakar Madu", quantity = 1, personIds = setOf(ani.id), isShared = false),
        BookedOrderItem(name = "Pizza Margherita", quantity = 1, personIds = setOf(budi.id, ani.id, reza.id), isShared = true),
        BookedOrderItem(name = "Es Teh Manis", quantity = 2, personIds = setOf(budi.id), isShared = false),
        BookedOrderItem(name = "Es Teh Manis", quantity = 1, personIds = setOf(ani.id), isShared = false),
        BookedOrderItem(name = "Kopi Susu Gula Aren", quantity = 1, personIds = setOf(reza.id), isShared = false),
      )

    _uiState.update {
      it.copy(
        billTitle = "Warung Kopi Nusantara",
        people = listOf(budi, ani, reza),
        bookedOrders = demoBooked,
        audioTranscripts =
          listOf(
            "Budi pesan nasi goreng 1 sama es teh 2, Ani ayam bakar sama es teh 1, Reza nasi goreng sama kopi susu gula aren, terus pizza margherita sharing bertiga."
          ),
        audioError = null,
        savedDraftSession = null,
      )
    }
    persistOrderBook(context)
  }

  private fun persistOrderBook(context: Context) {
    val state = _uiState.value
    OrderBookStore.saveSession(
      context,
      OrderBookSession(
        billTitle = state.billTitle,
        people = state.people,
        bookedOrders = state.bookedOrders,
        transcriptNotes = state.audioTranscripts,
      ),
    )
  }

  // MARK: - Receipt Scan & Auto-Mapping

  fun scanReceiptImage(context: Context, uri: Uri) {
    _uiState.update {
      it.copy(
        scannedImageUri = uri,
        isScanning = true,
        scanError = null,
        autoMatchNotice = null,
        activeTransactionId = null,
      )
    }

    viewModelScope.launch {
      val shareableUri = copyToShareableReceiptUri(context, uri)
      val aiConfig = ApiKeyStore.getAiConfig(context)

      var fallbackNotice: String? = null
      val result =
        if (aiConfig.isConfigured) {
          val aiResult =
            GeminiReceiptScanner.scanReceipt(
              context = context,
              uri = shareableUri,
              aiConfig = aiConfig,
              onQuotaUpdated = { quota -> updateCloudQuota(context, quota) },
            )
          if (aiResult.isSuccess && aiResult.getOrNull()?.items?.isNotEmpty() == true) {
            aiResult
          } else {
            val err = aiResult.exceptionOrNull()
            if (err is QuotaExceededException) {
              handleQuotaExceeded(context, err)
              fallbackNotice = "Kuota Cloud AI habis — struk diproses dengan OCR offline. Upgrade ke Pro untuk AI Cloud."
            } else {
              val reason = err?.localizedMessage ?: "hasil kosong"
              fallbackNotice = "${aiConfig.activeProviderLabel} gagal ($reason), beralih ke OCR offline."
            }
            ReceiptOcrHelper.scanReceiptFromUri(context, shareableUri)
          }
        } else {
          ReceiptOcrHelper.scanReceiptFromUri(context, shareableUri)
        }

      result
        .onSuccess { parsed ->
          _uiState.update { state ->
            state.copy(
              isScanning = false,
              scannedImageUri = shareableUri,
              billTitle = parsed.detectedMerchant ?: state.billTitle,
              items = parsed.items,
              extras = parsed.extras,
              rawOcrLines = parsed.rawLines,
              currentStep = SplitStep.REVIEW_ITEMS,
              scanError =
                fallbackNotice
                  ?: if (parsed.items.isEmpty()) {
                    "Struk terbaca, tapi item belum terdeteksi otomatis. Silakan tambah manual."
                  } else {
                    null
                  },
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isScanning = false,
              scanError = "Gagal membaca struk: ${error.localizedMessage ?: "Coba foto ulang lebih jelas"}",
            )
          }
        }
    }
  }

  fun proceedToMappingWithAutoMatch(context: Context) {
    val state = _uiState.value
    val alreadyMapped = state.items.any { it.assignedPersonIds.isNotEmpty() }
    if (!state.hasActiveOrderBook || state.people.isEmpty() || alreadyMapped) {
      goToStep(SplitStep.MAPPING)
      return
    }
    runAutoMapping(context, navigateToMapping = true)
  }

  fun rerunAutoMapping(context: Context) {
    if (!_uiState.value.hasActiveOrderBook) return
    runAutoMapping(context, navigateToMapping = false)
  }

  private fun runAutoMapping(context: Context, navigateToMapping: Boolean) {
    _uiState.update { it.copy(isAutoMatching = true, autoMatchNotice = null) }
    viewModelScope.launch {
      val state = _uiState.value
      val aiConfig = ApiKeyStore.getAiConfig(context)
      val baseItems = state.items.map { it.copy(assignedPersonIds = emptySet(), autoMappedFromAudio = false) }
      val matchResult =
        OrderBookMatcher.matchReceiptToOrderBook(
          billItems = baseItems,
          bookedOrders = state.bookedOrders,
          people = state.people,
          aiConfig = aiConfig,
          onQuotaUpdated = { quota -> updateCloudQuota(context, quota) },
        )

      val modeLabel = if (matchResult.usedAi) aiConfig.activeProviderLabel else "pencocokan lokal"
      val splitNote = if (matchResult.splitItemCount > 0) " • ${matchResult.splitItemCount} item dipecah sesuai porsi" else ""
      val unmatchedNote =
        if (matchResult.unmatchedItemCount > 0) " • ${matchResult.unmatchedItemCount} item perlu cek manual" else ""
      val notice =
        if (matchResult.matchedItemCount > 0) {
          "Auto-mapped ${matchResult.matchedItemCount} item dari Order Book ($modeLabel)$splitNote$unmatchedNote"
        } else {
          "Belum ada menu struk yang cocok otomatis dengan Order Book. Silakan pilih manual."
        }

      _uiState.update {
        it.copy(
          isAutoMatching = false,
          items = matchResult.resolvedItems,
          autoMatchNotice = notice,
          currentStep = if (navigateToMapping) SplitStep.MAPPING else it.currentStep,
        )
      }
    }
  }

  private suspend fun copyToShareableReceiptUri(context: Context, sourceUri: Uri): Uri =
    withContext(Dispatchers.IO) {
      runCatching {
        val imagesDir = File(context.cacheDir, "images").apply { mkdirs() }
        val targetFile = File(imagesDir, "bill_latest.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
          targetFile.outputStream().use { output -> input.copyTo(output) }
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)
      }.getOrDefault(sourceUri)
    }

  fun startManualBill() {
    _uiState.update {
      it.copy(
        items = emptyList(),
        extras = BillExtras(),
        scanError = null,
        autoMatchNotice = null,
        activeTransactionId = null,
        currentStep = SplitStep.REVIEW_ITEMS,
      )
    }
  }

  fun loadDemoReceipt() {
    val demoItems =
      listOf(
        BillItem(name = "Nasi Goreng Spesial", quantity = 2, totalPrice = 70000L),
        BillItem(name = "Ayam Bakar Madu", quantity = 1, totalPrice = 45000L),
        BillItem(name = "Pizza Margherita (Sharing)", quantity = 1, totalPrice = 96000L),
        BillItem(name = "Es Teh Manis", quantity = 3, totalPrice = 30000L),
        BillItem(name = "Kopi Susu Gula Aren", quantity = 1, totalPrice = 28000L),
      )
    _uiState.update {
      it.copy(
        billTitle = "Warung Kopi Nusantara",
        items = demoItems,
        extras = BillExtras(taxAmount = 26900L, serviceAmount = 13450L, discountAmount = 0L),
        scanError = null,
        autoMatchNotice = null,
        activeTransactionId = null,
        currentStep = SplitStep.REVIEW_ITEMS,
      )
    }
  }

  fun addItem(name: String, quantity: Int, totalPrice: Long) {
    if (name.isBlank() || totalPrice <= 0L) return
    val newItem = BillItem(name = name.trim(), quantity = quantity.coerceAtLeast(1), totalPrice = totalPrice)
    _uiState.update { it.copy(items = it.items + newItem) }
  }

  fun updateItem(id: String, name: String, quantity: Int, totalPrice: Long) {
    if (name.isBlank() || totalPrice <= 0L) return
    _uiState.update { state ->
      state.copy(
        items =
          state.items.map { item ->
            if (item.id == id) item.copy(name = name.trim(), quantity = quantity.coerceAtLeast(1), totalPrice = totalPrice)
            else item
          }
      )
    }
  }

  fun deleteItem(id: String) {
    _uiState.update { state -> state.copy(items = state.items.filterNot { it.id == id }) }
  }

  fun updateExtras(taxAmount: Long, serviceAmount: Long, discountAmount: Long) {
    _uiState.update {
      it.copy(
        extras =
          BillExtras(
            taxAmount = taxAmount.coerceAtLeast(0L),
            serviceAmount = serviceAmount.coerceAtLeast(0L),
            discountAmount = discountAmount.coerceAtLeast(0L),
          )
      )
    }
  }

  fun addPerson(name: String, phoneNumber: String, context: Context? = null) {
    val cleanName = name.trim()
    val normalizedPhone = Formatters.normalizeWhatsAppNumber(phoneNumber)
    if (cleanName.isBlank()) return

    val currentPeople = _uiState.value.people
    if (normalizedPhone.isNotBlank()) {
      val alreadyExistsByPhone =
        currentPeople.any {
          it.hasWhatsAppNumber && Formatters.normalizeWhatsAppNumber(it.phoneNumber) == normalizedPhone
        }
      if (alreadyExistsByPhone) return

      val tempMatch =
        PersonNameMatcher.findBestMatch(cleanName, currentPeople.filter { !it.hasWhatsAppNumber }) { it.name }
      if (tempMatch != null) {
        linkPersonContact(tempMatch.id, cleanName, phoneNumber, context)
        return
      }
    } else {
      val alreadyExistsByName = currentPeople.any { it.name.equals(cleanName, ignoreCase = true) }
      if (alreadyExistsByName) return
    }

    val person = Person(name = cleanName, phoneNumber = phoneNumber.trim())
    _uiState.update { it.copy(people = it.people + person) }
    if (context != null && _uiState.value.hasActiveOrderBook) persistOrderBook(context)
  }

  fun linkPersonContact(personId: String, newName: String? = null, phoneNumber: String, context: Context? = null) {
    val cleanName = newName?.trim()?.takeIf { it.isNotBlank() }
    val normalizedPhone = Formatters.normalizeWhatsAppNumber(phoneNumber)
    if (cleanName == null && normalizedPhone.isBlank()) return
    _uiState.update { state ->
      state.copy(
        people =
          state.people.map { person ->
            if (person.id == personId) {
              person.copy(
                name = cleanName ?: person.name,
                phoneNumber = if (normalizedPhone.isNotBlank()) phoneNumber.trim() else person.phoneNumber,
              )
            } else {
              person
            }
          }
      )
    }
    if (context != null && _uiState.value.hasActiveOrderBook) persistOrderBook(context)
    if (context != null && _uiState.value.activeTransactionId != null) saveCurrentTransactionToHistory(context)
  }

  fun removePerson(personId: String, context: Context? = null) {
    _uiState.update { state ->
      state.copy(
        people = state.people.filterNot { it.id == personId },
        items = state.items.map { item -> item.copy(assignedPersonIds = item.assignedPersonIds - personId) },
        bookedOrders =
          state.bookedOrders.map { order ->
            val updated = order.personIds - personId
            order.copy(personIds = updated, isShared = updated.size > 1)
          },
      )
    }
    if (context != null && _uiState.value.hasActiveOrderBook) persistOrderBook(context)
  }

  fun toggleItemAssignee(itemId: String, personId: String) {
    _uiState.update { state ->
      state.copy(
        items =
          state.items.map { item ->
            if (item.id == itemId) {
              val updated = if (personId in item.assignedPersonIds) item.assignedPersonIds - personId else item.assignedPersonIds + personId
              item.copy(assignedPersonIds = updated, autoMappedFromAudio = false)
            } else {
              item
            }
          }
      )
    }
  }

  fun splitAllEqually() {
    val allPersonIds = _uiState.value.people.map { it.id }.toSet()
    if (allPersonIds.isEmpty()) return
    _uiState.update { state ->
      state.copy(items = state.items.map { it.copy(assignedPersonIds = allPersonIds, autoMappedFromAudio = false) })
    }
  }

  fun markPersonSent(personId: String, sent: Boolean = true, context: Context? = null) {
    val now = if (sent) System.currentTimeMillis() else null
    if (context != null) OrderBookStore.clearSession(context)
    _uiState.update { state ->
      state.copy(
        people =
          state.people.map { person ->
            if (person.id == personId) person.copy(isSent = sent, sentAtEpochMs = now) else person
          },
        bookedOrders = emptyList(),
        audioTranscripts = emptyList(),
        savedDraftSession = null,
      )
    }
    if (context != null) saveCurrentTransactionToHistory(context)
  }

  fun togglePersonPaid(personId: String, context: Context? = null) {
    if (context != null) OrderBookStore.clearSession(context)
    _uiState.update { state ->
      state.copy(
        people =
          state.people.map { person ->
            if (person.id == personId) {
              val nextPaid = !person.isPaid
              person.copy(
                isPaid = nextPaid,
                paidAtEpochMs = if (nextPaid) System.currentTimeMillis() else null,
              )
            } else {
              person
            }
          },
        bookedOrders = emptyList(),
        audioTranscripts = emptyList(),
        savedDraftSession = null,
      )
    }
    if (context != null) saveCurrentTransactionToHistory(context)
  }

  fun setNarrativeMode(context: Context, mode: WhatsAppNarrativeMode) {
    _uiState.update { it.copy(narrativeMode = mode) }
    if (mode == WhatsAppNarrativeMode.OFF) {
      lastNarrativeSignature = null
      _uiState.update { it.copy(personNarratives = emptyMap(), isGeneratingNarratives = false) }
    } else {
      ensureNarrativesGenerated(context, forceRegenerate = true)
    }
  }

  fun ensureNarrativesGenerated(context: Context, forceRegenerate: Boolean = false) {
    val state = _uiState.value
    if (state.narrativeMode == WhatsAppNarrativeMode.OFF) return
    val summaries = state.summaries
    if (summaries.isEmpty()) return

    val signature =
      "${state.narrativeMode.name}|${state.billTitle}|" +
        summaries.joinToString(";") { s ->
          "${s.person.id}:${s.items.joinToString(",") { "${it.item.name}:${it.item.quantity}/${it.splitCount}" }}"
        }

    if (!forceRegenerate && signature == lastNarrativeSignature && state.personNarratives.isNotEmpty()) return
    if (state.isGeneratingNarratives && !forceRegenerate) return

    lastNarrativeSignature = signature
    _uiState.update { it.copy(isGeneratingNarratives = true) }

    viewModelScope.launch {
      val aiConfig = ApiKeyStore.getAiConfig(context)
      val generated =
        WhatsAppNarrativeGenerator.generateNarratives(
          summaries = summaries,
          billTitle = state.billTitle,
          mode = state.narrativeMode,
          aiConfig = aiConfig,
          onQuotaUpdated = { quota -> updateCloudQuota(context, quota) },
        )
      _uiState.update { current ->
        if (current.narrativeMode == WhatsAppNarrativeMode.OFF) {
          current.copy(isGeneratingNarratives = false, personNarratives = emptyMap())
        } else {
          current.copy(isGeneratingNarratives = false, personNarratives = generated)
        }
      }
    }
  }

  fun finishTransaction(context: Context, openHistory: Boolean) {
    saveCurrentTransactionToHistory(context)
    OrderBookStore.clearSession(context)
    val s = _uiState.value
    lastNarrativeSignature = null
    _uiState.value =
      BagiRataUiState(
        selectedTab = if (openHistory) MainTab.HISTORY else MainTab.HOME,
        currentStep = SplitStep.SCAN,
        narrativeMode = s.defaultNarrativeMode,
        defaultNarrativeMode = s.defaultNarrativeMode,
        transactionHistory = s.transactionHistory,
        paymentProfile = s.paymentProfile,
        friendCircles = s.friendCircles,
        tripSession = s.tripSession,
        authSession = s.authSession,
        aiConfig = s.aiConfig,
        showAuthScreen = false,
        hasEnteredGuestSession = s.hasEnteredGuestSession,
      )
  }

  fun resetAll(context: Context? = null) {
    if (context != null) {
      OrderBookStore.clearSession(context)
    }
    val s = _uiState.value
    lastNarrativeSignature = null
    _uiState.value =
      BagiRataUiState(
        selectedTab = MainTab.HOME,
        currentStep = SplitStep.SCAN,
        narrativeMode = s.defaultNarrativeMode,
        defaultNarrativeMode = s.defaultNarrativeMode,
        transactionHistory = s.transactionHistory,
        paymentProfile = s.paymentProfile,
        friendCircles = s.friendCircles,
        tripSession = s.tripSession,
        authSession = s.authSession,
        aiConfig = s.aiConfig,
        showAuthScreen = false,
        hasEnteredGuestSession = s.hasEnteredGuestSession,
      )
  }
}
