package com.bagirata.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bagirata.app.R
import com.bagirata.app.data.ApiKeyStore
import com.bagirata.app.ui.screens.MappingScreen
import com.bagirata.app.ui.screens.OrderBookScreen
import com.bagirata.app.ui.screens.ReviewItemsScreen
import com.bagirata.app.ui.screens.ScanBillScreen
import com.bagirata.app.ui.screens.SendWhatsAppScreen
import com.bagirata.app.ui.screens.TransactionHistoryScreen
import com.bagirata.app.ui.theme.BagiRataColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BagiRataApp(
  viewModel: BagiRataViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  var showSettingsDialog by remember { mutableStateOf(false) }
  var hasGeminiKey by remember { mutableStateOf(ApiKeyStore.getGeminiApiKey(context).isNotBlank()) }

  LaunchedEffect(Unit) {
    viewModel.initDraftIfNeeded(context)
  }

  fun navigateBack() {
    when (uiState.currentStep) {
      SplitStep.SCAN -> Unit
      SplitStep.HISTORY -> viewModel.goToStep(SplitStep.SCAN)
      SplitStep.ORDER_BOOK -> viewModel.goToStep(SplitStep.SCAN)
      SplitStep.REVIEW_ITEMS -> viewModel.goToStep(SplitStep.SCAN)
      SplitStep.MAPPING -> viewModel.goToStep(SplitStep.REVIEW_ITEMS)
      SplitStep.SEND_WHATSAPP -> viewModel.goToStep(SplitStep.MAPPING)
    }
  }

  BackHandler(enabled = uiState.currentStep != SplitStep.SCAN) {
    navigateBack()
  }

  Scaffold(
    containerColor = BagiRataColors.Background,
    topBar = {
      Column(modifier = Modifier.background(BagiRataColors.SurfaceCard)) {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(containerColor = BagiRataColors.SurfaceCard),
          title = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(BagiRataColors.LogoNavy)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
              ) {
                Image(
                  painter = painterResource(id = R.drawable.bagirata_logo),
                  contentDescription = "BagiRata Logo",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.height(26.dp),
                )
              }
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(50))
                    .background(BagiRataColors.EmeraldDeep)
                    .border(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
              ) {
                Text(
                  text = uiState.currentStep.title,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.EmeraldPrimary,
                )
              }
            }
          },
          navigationIcon = {
            if (uiState.currentStep != SplitStep.SCAN) {
              IconButton(onClick = ::navigateBack) {
                Icon(
                  Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = "Kembali",
                  tint = BagiRataColors.TextPrimary,
                )
              }
            }
          },
          actions = {
            IconButton(
              onClick = {
                if (uiState.currentStep == SplitStep.HISTORY) {
                  viewModel.goToStep(SplitStep.SCAN)
                } else {
                  viewModel.openHistoryScreen()
                }
              }
            ) {
              Icon(
                Icons.Default.History,
                contentDescription = "Riwayat Transaksi",
                tint =
                  if (uiState.currentStep == SplitStep.HISTORY) {
                    BagiRataColors.EmeraldPrimary
                  } else {
                    BagiRataColors.TextMuted
                  },
              )
            }
            IconButton(onClick = { showSettingsDialog = true }) {
              Icon(
                Icons.Default.Settings,
                contentDescription = "Pengaturan API Key",
                tint = if (hasGeminiKey) BagiRataColors.EmeraldPrimary else BagiRataColors.TextMuted,
              )
            }
          },
        )

        when (uiState.currentStep) {
          SplitStep.ORDER_BOOK -> {
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 6.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(BagiRataColors.EmeraldDeep)
                  .border(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                  .padding(horizontal = 12.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                Icons.Default.Mic,
                contentDescription = null,
                tint = BagiRataColors.EmeraldPrimary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Pra-Bill • Catat & rekam pesanan dulu, auto-map saat struk keluar",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = BagiRataColors.EmeraldPrimary,
              )
            }
          }

          SplitStep.HISTORY -> Unit

          else -> {
            StepIndicatorRow(
              currentStep = uiState.currentStep,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
          }
        }

        HorizontalDivider(color = BagiRataColors.BorderSubtle)
      }
    },
  ) { innerPadding ->
    val contentModifier = Modifier.fillMaxSize().padding(innerPadding)
    when (uiState.currentStep) {
      SplitStep.HISTORY ->
        TransactionHistoryScreen(
          uiState = uiState,
          onOpenTransaction = viewModel::openTransactionFromHistory,
          onDeleteTransaction = { id -> viewModel.deleteTransactionFromHistory(context, id) },
          onClearAllHistory = { viewModel.clearAllHistory(context) },
          onStartNewScan = { viewModel.goToStep(SplitStep.SCAN) },
          modifier = contentModifier,
        )

      SplitStep.ORDER_BOOK ->
        OrderBookScreen(
          uiState = uiState,
          hasGeminiKey = hasGeminiKey,
          onOpenSettings = { showSettingsDialog = true },
          onUpdateBillTitle = { title -> viewModel.updateBillTitle(title, context) },
          onAddPerson = { name, phone -> viewModel.addPerson(name, phone, context) },
          onLinkPersonContact = { id, name, phone -> viewModel.linkPersonContact(id, name, phone, context) },
          onRemovePerson = { id -> viewModel.removePerson(id, context) },
          onAudioRecorded = { file -> viewModel.processRecordedAudio(context, file) },
          onOfflineTranscript = { text -> viewModel.processOfflineTranscript(context, text) },
          onAddBookedOrder = { name, qty, pIds, shared -> viewModel.addBookedOrder(context, name, qty, pIds, shared) },
          onUpdateBookedOrder = { id, name, qty, pIds, shared ->
            viewModel.updateBookedOrder(context, id, name, qty, pIds, shared)
          },
          onDeleteBookedOrder = { id -> viewModel.deleteBookedOrder(context, id) },
          onToggleBookedOrderPerson = { orderId, personId ->
            viewModel.toggleBookedOrderPerson(context, orderId, personId)
          },
          onLoadDemoOrderBook = { viewModel.loadDemoOrderBook(context) },
          onProceedToScanBill = { viewModel.goToStep(SplitStep.SCAN) },
          modifier = contentModifier,
        )

      SplitStep.SCAN ->
        ScanBillScreen(
          uiState = uiState,
          hasGeminiKey = hasGeminiKey,
          onOpenSettings = { showSettingsDialog = true },
          onOpenOrderBook = { viewModel.openOrderBook(context) },
          onOpenHistory = { viewModel.openHistoryScreen() },
          onResumeSavedOrderBook = { viewModel.resumeSavedOrderBook() },
          onDiscardOrderBook = { viewModel.discardOrderBook(context) },
          onImageSelected = { uri -> viewModel.scanReceiptImage(context, uri) },
          onStartManual = { viewModel.startManualBill() },
          onLoadDemo = { viewModel.loadDemoReceipt() },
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
          onLinkPersonContact = { id, name, phone -> viewModel.linkPersonContact(id, name, phone, context) },
          onEnsureNarratives = { force -> viewModel.ensureNarrativesGenerated(context, forceRegenerate = force) },
          onSelectNarrativeMode = { mode -> viewModel.setNarrativeMode(context, mode) },
          onResetAll = { viewModel.resetAll(context) },
          modifier = contentModifier,
        )
    }
  }

  if (showSettingsDialog) {
    GeminiApiKeyDialog(
      initialKey = ApiKeyStore.getGeminiApiKey(context),
      onDismiss = { showSettingsDialog = false },
      onSave = { newKey ->
        ApiKeyStore.setGeminiApiKey(context, newKey)
        hasGeminiKey = newKey.trim().isNotBlank()
        showSettingsDialog = false
      },
    )
  }
}

@Composable
private fun GeminiApiKeyDialog(
  initialKey: String,
  onDismiss: () -> Unit,
  onSave: (String) -> Unit,
) {
  var keyInput by remember { mutableStateOf(initialKey) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text("Pengaturan Gemini AI", fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Masukkan Gemini API Key dari Google AI Studio (aistudio.google.com/apikey) untuk scan struk, analisis rekaman audio pesanan, auto-mapping, dan catatan WA AI. Kosongkan untuk memakai mode offline.",
          style = MaterialTheme.typography.bodySmall,
          color = BagiRataColors.TextMuted,
        )
        OutlinedTextField(
          value = keyInput,
          onValueChange = { keyInput = it },
          label = { Text("Gemini API Key") },
          placeholder = { Text("AIza...") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(onClick = { onSave(keyInput) }) {
        Text("Simpan")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Batal")
      }
    },
  )
}

@Composable
private fun StepIndicatorRow(
  currentStep: SplitStep,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    SplitStep.mainFlowSteps.forEach { step ->
      val isActive = step == currentStep
      val isCompleted = step.stepNumber < currentStep.stepNumber
      val pillColor =
        when {
          isActive -> BagiRataColors.EmeraldDeep
          isCompleted -> BagiRataColors.SuccessBg
          else -> BagiRataColors.SurfaceElevated
        }
      val borderColor =
        when {
          isActive -> BagiRataColors.EmeraldPrimary
          isCompleted -> BagiRataColors.SuccessGreen.copy(alpha = 0.45f)
          else -> BagiRataColors.BorderSubtle
        }
      val badgeBg =
        when {
          isActive -> BagiRataColors.EmeraldPrimary
          isCompleted -> BagiRataColors.SuccessGreen
          else -> BagiRataColors.BorderSubtle
        }
      val textColor =
        when {
          isActive -> BagiRataColors.EmeraldPrimary
          isCompleted -> BagiRataColors.SuccessGreen
          else -> BagiRataColors.TextMuted
        }

      Row(
        modifier =
          Modifier
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(pillColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .padding(vertical = 6.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier
              .size(18.dp)
              .clip(CircleShape)
              .background(badgeBg),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = step.stepNumber.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isActive || isCompleted) BagiRataColors.OnPrimary else BagiRataColors.TextPrimary,
          )
        }
        Spacer(modifier = Modifier.width(5.dp))
        Text(
          text = step.title.substringBefore(" "),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
          color = textColor,
          maxLines = 1,
        )
      }
    }
  }
}
