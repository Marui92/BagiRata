package com.bagirata.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bagirata.app.R
import com.bagirata.app.ui.screens.AuthScreen
import com.bagirata.app.ui.screens.GroupsScreen
import com.bagirata.app.ui.screens.MappingScreen
import com.bagirata.app.ui.screens.OrderBookScreen
import com.bagirata.app.ui.screens.ProfileScreen
import com.bagirata.app.ui.screens.ReviewItemsScreen
import com.bagirata.app.ui.screens.ScanBillScreen
import com.bagirata.app.ui.screens.SendWhatsAppScreen
import com.bagirata.app.ui.screens.TransactionHistoryScreen
import com.bagirata.app.ui.screens.TripSettlementScreen
import com.bagirata.app.ui.screens.UpgradeProScreen
import com.bagirata.app.ui.theme.BagiRataColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BagiRataApp(
  viewModel: BagiRataViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current

  LaunchedEffect(Unit) {
    viewModel.initDraftIfNeeded(context)
  }

  if (uiState.showAuthScreen) {
    BackHandler(enabled = uiState.hasEnteredGuestSession) {
      viewModel.continueAsGuest(context)
    }
    AuthScreen(
      uiState = uiState,
      onLogin = { email, password -> viewModel.loginWithEmail(context, email, password) },
      onRegister = { name, email, password -> viewModel.registerWithEmail(context, name, email, password) },
      onGoogleIdToken = { idToken -> viewModel.loginWithGoogleToken(context, idToken) },
      onLocalAuthError = { msg -> viewModel.setLocalAuthError(msg) },
      onContinueAsGuest = { viewModel.continueAsGuest(context) },
    )
    return
  }

  if (uiState.showUpgradeSheet) {
    BackHandler { viewModel.dismissUpgradeSheet() }
    UpgradeProScreen(
      uiState = uiState,
      onDismiss = { viewModel.dismissUpgradeSheet() },
      onClaimTrial = { viewModel.claimProTrial(context) },
      onRedeemVoucher = { code -> viewModel.redeemProVoucher(context, code) },
      onRequestUpgrade = { planCode -> viewModel.requestProUpgrade(context, planCode) },
      onCancelPro = { viewModel.cancelProSubscription(context) },
      onOpenAdvancedByok = { viewModel.openAdvancedByokFromUpgrade() },
    )
    return
  }

  fun navigateBack() {
    when {
      !uiState.isOnMainHub -> {
        when (uiState.currentStep) {
          SplitStep.TRIP -> viewModel.goToStep(SplitStep.SCAN)
          SplitStep.HISTORY -> viewModel.goToStep(SplitStep.SCAN)
          SplitStep.ORDER_BOOK -> viewModel.goToStep(SplitStep.SCAN)
          SplitStep.REVIEW_ITEMS -> viewModel.goToStep(SplitStep.SCAN)
          SplitStep.MAPPING -> viewModel.goToStep(SplitStep.REVIEW_ITEMS)
          SplitStep.SEND_WHATSAPP -> viewModel.goToStep(SplitStep.MAPPING)
          SplitStep.SCAN -> Unit
        }
      }
      uiState.selectedTab != MainTab.HOME -> viewModel.selectTab(MainTab.HOME)
      else -> Unit
    }
  }

  BackHandler(enabled = !uiState.isOnMainHub || uiState.selectedTab != MainTab.HOME) {
    navigateBack()
  }

  val isWizardSubStep =
    uiState.currentStep == SplitStep.REVIEW_ITEMS ||
      uiState.currentStep == SplitStep.MAPPING ||
      uiState.currentStep == SplitStep.SEND_WHATSAPP

  Scaffold(
    containerColor = BagiRataColors.Background,
    topBar = {
      Surface(
        color = if (uiState.isOnMainHub && uiState.selectedTab == MainTab.HOME) BagiRataColors.Background else BagiRataColors.SurfaceCard,
        shadowElevation = if (uiState.isOnMainHub && uiState.selectedTab == MainTab.HOME) 0.dp else 3.dp,
      ) {
        Column {
          TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            title = {
              if (uiState.isOnMainHub) {
                when (uiState.selectedTab) {
                  MainTab.HOME ->
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Image(
                        painter = painterResource(id = R.drawable.bagirata_mark),
                        contentDescription = "BagiRata",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(30.dp),
                      )
                      Text(
                        text = "BagiRata",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = BagiRataColors.TextPrimary,
                      )
                    }
                  MainTab.HISTORY -> Text("Riwayat & Statistik", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = BagiRataColors.TextPrimary)
                  MainTab.GROUPS -> Text("Grup & Trip", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = BagiRataColors.TextPrimary)
                  MainTab.PROFILE -> Text("Profil & Pembayaran", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = BagiRataColors.TextPrimary)
                }
              } else {
                Text(
                  text =
                    when (uiState.currentStep) {
                      SplitStep.TRIP -> "Mode Trip / Multi-Talangan"
                      SplitStep.HISTORY -> "Riwayat Transaksi"
                      SplitStep.ORDER_BOOK -> "Book Pesanan & Audio"
                      SplitStep.REVIEW_ITEMS -> "Cek Daftar Item"
                      SplitStep.MAPPING -> "Mapping Pesanan"
                      SplitStep.SEND_WHATSAPP -> "Kirim Tagihan WA"
                      SplitStep.SCAN -> "BagiRata"
                    },
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.TextPrimary,
                )
              }
            },
            navigationIcon = {
              if (!uiState.isOnMainHub) {
                Box(modifier = Modifier.padding(start = 8.dp)) {
                  SoftCircleIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali",
                    tint = BagiRataColors.TextPrimary,
                    onClick = ::navigateBack,
                  )
                }
              }
            },
          )

          if (isWizardSubStep) {
            ModernStepProgressBar(
              currentStep = uiState.currentStep,
              modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            )
          }
        }
      }
    },
    bottomBar = {
      if (uiState.isOnMainHub) {
        Surface(color = BagiRataColors.SurfaceCard, shadowElevation = 10.dp) {
          NavigationBar(
            containerColor = BagiRataColors.SurfaceCard,
            tonalElevation = 0.dp,
          ) {
            val navItems =
              listOf(
                Triple(MainTab.HOME, Icons.Default.Home, "Beranda"),
                Triple(MainTab.HISTORY, Icons.Default.History, "Riwayat"),
                Triple(MainTab.GROUPS, Icons.Default.Groups, "Grup"),
                Triple(MainTab.PROFILE, Icons.Default.Person, "Profil"),
              )
            navItems.forEach { (tab, icon, label) ->
              val selected = uiState.selectedTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(tab) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = BagiRataColors.EmeraldPrimary,
                    selectedTextColor = BagiRataColors.EmeraldPrimary,
                    indicatorColor = BagiRataColors.EmeraldDeep,
                    unselectedIconColor = BagiRataColors.TextMuted,
                    unselectedTextColor = BagiRataColors.TextMuted,
                  ),
              )
            }
          }
        }
      }
    },
  ) { innerPadding ->
    val contentModifier = Modifier.fillMaxSize().padding(innerPadding)

    if (uiState.isOnMainHub) {
      when (uiState.selectedTab) {
        MainTab.HOME ->
          ScanBillScreen(
            uiState = uiState,
            aiConfig = uiState.aiConfig,
            onOpenAuth = { viewModel.openAuthScreen() },
            onOpenUpgrade = { viewModel.openUpgradeSheet(context) },
            onOpenSettings = { viewModel.selectTab(MainTab.PROFILE) },
            onOpenOrderBook = { viewModel.openOrderBook(context) },
            onOpenHistory = { viewModel.selectTab(MainTab.HISTORY) },
            onOpenTripMode = { viewModel.openTripScreen() },
            onOpenTransaction = viewModel::openTransactionFromHistory,
            onResumeSavedOrderBook = { viewModel.resumeSavedOrderBook() },
            onDiscardOrderBook = { viewModel.discardOrderBook(context) },
            onImageSelected = { uri -> viewModel.scanReceiptImage(context, uri) },
            onStartManual = { viewModel.startManualBill() },
            onLoadDemo = { viewModel.loadDemoReceipt() },
            modifier = contentModifier,
          )

        MainTab.HISTORY ->
          TransactionHistoryScreen(
            uiState = uiState,
            onOpenTransaction = viewModel::openTransactionFromHistory,
            onDeleteTransaction = { id -> viewModel.deleteTransactionFromHistory(context, id) },
            onClearAllHistory = { viewModel.clearAllHistory(context) },
            onStartNewScan = { viewModel.selectTab(MainTab.HOME) },
            modifier = contentModifier,
          )

        MainTab.GROUPS ->
          GroupsScreen(
            uiState = uiState,
            onCreateCircle = { name, emoji -> viewModel.createFriendCircle(context, name, emoji) },
            onDeleteCircle = { id -> viewModel.deleteFriendCircle(context, id) },
            onAddMemberToCircle = { circleId, name, phone -> viewModel.addMemberToCircle(context, circleId, name, phone) },
            onRemoveMemberFromCircle = { circleId, memberId -> viewModel.removeMemberFromCircle(context, circleId, memberId) },
            onOpenTripMode = { viewModel.openTripScreen() },
            modifier = contentModifier,
          )

        MainTab.PROFILE ->
          ProfileScreen(
            uiState = uiState,
            onAddPaymentAccount = { prov, num, holder -> viewModel.addPaymentAccount(context, prov, num, holder) },
            onTogglePaymentAccount = { id -> viewModel.togglePaymentAccount(context, id) },
            onDeletePaymentAccount = { id -> viewModel.deletePaymentAccount(context, id) },
            onSetIncludePaymentInWa = { inc -> viewModel.setIncludePaymentInWhatsApp(context, inc) },
            onSaveQrisImage = { uri -> viewModel.saveQrisImage(context, uri) },
            onClearQrisImage = { viewModel.clearQrisImage(context) },
            onGetShareableQrisUri = { viewModel.getShareableQrisUri(context) },
            aiConfig = uiState.aiConfig,
            onSaveAiConfig = { newConfig -> viewModel.saveAiConfig(context, newConfig) },
            onSwitchToCloudAi = { viewModel.switchToCloudAi(context) },
            onOpenAuth = { viewModel.openAuthScreen() },
            onOpenUpgrade = { viewModel.openUpgradeSheet(context) },
            onSyncNow = { viewModel.syncNow(context, silent = false) },
            onLogout = { viewModel.logout(context) },
            onUpdateAccountProfile = { name, curPwd, newPwd, cb ->
              viewModel.updateAccountProfile(context, name, curPwd, newPwd, cb)
            },
            onDeleteAccount = { cb -> viewModel.deleteAccount(context, cb) },
            onSaveServerSettings = { url, clientId -> viewModel.saveServerSettings(context, url, clientId) },
            onSetDefaultNarrativeMode = { mode -> viewModel.setDefaultNarrativeMode(context, mode) },
            modifier = contentModifier,
          )
      }
    } else {
      when (uiState.currentStep) {
        SplitStep.TRIP ->
          TripSettlementScreen(
            uiState = uiState,
            onUpdateTripTitle = { title -> viewModel.updateTripTitle(context, title) },
            onAddTripPerson = { name, phone -> viewModel.addTripPerson(context, name, phone) },
            onApplyCircleToTrip = { circle -> viewModel.applyCircleToTrip(circle, context) },
            onRemoveTripPerson = { id -> viewModel.removeTripPerson(context, id) },
            onAddTripExpense = { title, amt, payer, split -> viewModel.addTripExpense(context, title, amt, payer, split) },
            onDeleteTripExpense = { id -> viewModel.deleteTripExpense(context, id) },
            onLoadDemoTrip = { viewModel.loadDemoTrip(context) },
            onResetTrip = { viewModel.resetTrip(context) },
            modifier = contentModifier,
          )

        SplitStep.ORDER_BOOK ->
          OrderBookScreen(
            uiState = uiState,
            aiConfig = uiState.aiConfig,
            onOpenSettings = { viewModel.selectTab(MainTab.PROFILE) },
            onUpdateBillTitle = { title -> viewModel.updateBillTitle(title, context) },
            onAddPerson = { name, phone -> viewModel.addPerson(name, phone, context) },
            onApplyCircle = { circle -> viewModel.applyCircleToCurrentBill(circle, context) },
            onLinkPersonContact = { id, name, phone -> viewModel.linkPersonContact(id, name, phone, context) },
            onRemovePerson = { id -> viewModel.removePerson(id, context) },
            onAudioRecorded = { file -> viewModel.processRecordedAudio(context, file) },
            onOfflineTranscript = { text -> viewModel.processOfflineTranscript(context, text) },
            onAddBookedOrder = { name, qty, pIds, shared -> viewModel.addBookedOrder(context, name, qty, pIds, shared) },
            onUpdateBookedOrder = { id, name, qty, pIds, shared -> viewModel.updateBookedOrder(context, id, name, qty, pIds, shared) },
            onDeleteBookedOrder = { id -> viewModel.deleteBookedOrder(context, id) },
            onToggleBookedOrderPerson = { orderId, personId -> viewModel.toggleBookedOrderPerson(context, orderId, personId) },
            onLoadDemoOrderBook = { viewModel.loadDemoOrderBook(context) },
            onProceedToScanBill = { viewModel.goToStep(SplitStep.SCAN) },
            modifier = contentModifier,
          )

        SplitStep.REVIEW_ITEMS ->
          ReviewItemsScreen(
            uiState = uiState,
            onUpdateBillTitle = { title -> viewModel.updateBillTitle(title, context) },
            onAddItem = viewModel::addItem,
            onUpdateItem = viewModel::updateItem,
            onDeleteItem = viewModel::deleteItem,
            onUpdateExtras = viewModel::updateExtras,
            onNext = { viewModel.proceedToMappingWithAutoMatch(context) },
            modifier = contentModifier,
          )

        SplitStep.MAPPING ->
          MappingScreen(
            uiState = uiState,
            onAddPerson = { name, phone -> viewModel.addPerson(name, phone, context) },
            onApplyCircle = { circle -> viewModel.applyCircleToCurrentBill(circle, context) },
            onLinkPersonContact = { id, name, phone -> viewModel.linkPersonContact(id, name, phone, context) },
            onRemovePerson = { id -> viewModel.removePerson(id, context) },
            onToggleAssignee = viewModel::toggleItemAssignee,
            onSplitAllEqually = viewModel::splitAllEqually,
            onRerunAutoMapping = { viewModel.rerunAutoMapping(context) },
            onNext = { viewModel.proceedToSendWhatsApp(context) },
            modifier = contentModifier,
          )

        SplitStep.SEND_WHATSAPP ->
          SendWhatsAppScreen(
            uiState = uiState,
            onMarkSent = { personId -> viewModel.markPersonSent(personId, sent = true, context = context) },
            onTogglePaid = { personId -> viewModel.togglePersonPaid(personId, context = context) },
            onLinkPersonContact = { id, name, phone -> viewModel.linkPersonContact(id, name, phone, context) },
            onEnsureNarratives = { force -> viewModel.ensureNarrativesGenerated(context, forceRegenerate = force) },
            onSelectNarrativeMode = { mode -> viewModel.setNarrativeMode(context, mode) },
            onCreateSharedBill = { viewModel.createOrUpdateSharedBill(context) },
            onFinishTransaction = { openHistory -> viewModel.finishTransaction(context, openHistory) },
            onResetAll = { viewModel.resetAll(context) },
            modifier = contentModifier,
          )

        SplitStep.HISTORY, SplitStep.SCAN -> Unit
      }
    }
  }
}

@Composable
private fun SoftCircleIconButton(
  icon: ImageVector,
  contentDescription: String,
  tint: Color,
  onClick: () -> Unit,
) {
  Surface(
    shape = CircleShape,
    color = BagiRataColors.SurfaceCard,
    shadowElevation = 2.dp,
    modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
  }
}

@Composable
private fun ModernStepProgressBar(
  currentStep: SplitStep,
  modifier: Modifier = Modifier,
) {
  val steps = SplitStep.mainFlowSteps
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    steps.forEachIndexed { index, step ->
      val isActive = step == currentStep
      val isCompleted = step.stepNumber < currentStep.stepNumber

      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier =
            Modifier
              .size(22.dp)
              .clip(CircleShape)
              .background(
                when {
                  isCompleted -> BagiRataColors.SuccessGreen
                  isActive -> BagiRataColors.EmeraldPrimary
                  else -> BagiRataColors.SurfaceElevated
                }
              ),
          contentAlignment = Alignment.Center,
        ) {
          if (isCompleted) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
          } else {
            Text(
              text = step.stepNumber.toString(),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (isActive) Color.White else BagiRataColors.TextMuted,
            )
          }
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = step.title.substringBefore(" "),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = if (isActive || isCompleted) FontWeight.Bold else FontWeight.Medium,
          color =
            when {
              isActive -> BagiRataColors.EmeraldPrimary
              isCompleted -> BagiRataColors.SuccessGreen
              else -> BagiRataColors.TextMuted
            },
          maxLines = 1,
        )
      }

      if (index < steps.lastIndex) {
        Box(
          modifier =
            Modifier
              .weight(1f)
              .padding(horizontal = 6.dp)
              .height(2.5.dp)
              .clip(RoundedCornerShape(50))
              .background(
                if (step.stepNumber < currentStep.stepNumber) {
                  Brush.horizontalGradient(listOf(BagiRataColors.SuccessGreen, BagiRataColors.EmeraldPrimary))
                } else {
                  Brush.horizontalGradient(listOf(BagiRataColors.BorderSubtle, BagiRataColors.BorderSubtle))
                }
              )
        )
      }
    }
  }
}
