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
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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

  val isWizardSubStep =
    uiState.currentStep == SplitStep.REVIEW_ITEMS ||
      uiState.currentStep == SplitStep.MAPPING ||
      uiState.currentStep == SplitStep.SEND_WHATSAPP

  Scaffold(
    containerColor = BagiRataColors.Background,
    topBar = {
      Surface(
        color = if (uiState.currentStep == SplitStep.SCAN) BagiRataColors.Background else BagiRataColors.SurfaceCard,
        shadowElevation = if (uiState.currentStep == SplitStep.SCAN) 0.dp else 3.dp,
      ) {
        Column {
          TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            title = {
              if (uiState.currentStep == SplitStep.SCAN) {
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
              } else {
                Text(
                  text =
                    when (uiState.currentStep) {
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
              if (uiState.currentStep != SplitStep.SCAN) {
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
            actions = {
              Row(
                modifier = Modifier.padding(end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                SoftCircleIconButton(
                  icon = Icons.Default.History,
                  contentDescription = "Riwayat Transaksi",
                  tint =
                    if (uiState.currentStep == SplitStep.HISTORY) {
                      BagiRataColors.EmeraldPrimary
                    } else {
                      BagiRataColors.TextPrimary
                    },
                  badgeCount = uiState.transactionHistory.size.takeIf { it > 0 && uiState.currentStep != SplitStep.HISTORY },
                  onClick = {
                    if (uiState.currentStep == SplitStep.HISTORY) {
                      viewModel.goToStep(SplitStep.SCAN)
                    } else {
                      viewModel.openHistoryScreen()
                    }
                  },
                )
                SoftCircleIconButton(
                  icon = Icons.Default.Settings,
                  contentDescription = "Pengaturan API Key",
                  tint = if (hasGeminiKey) BagiRataColors.EmeraldPrimary else BagiRataColors.TextPrimary,
                  showStatusDot = hasGeminiKey,
                  onClick = { showSettingsDialog = true },
                )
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
private fun SoftCircleIconButton(
  icon: ImageVector,
  contentDescription: String,
  tint: Color,
  badgeCount: Int? = null,
  showStatusDot: Boolean = false,
  onClick: () -> Unit,
) {
  Box(contentAlignment = Alignment.TopEnd) {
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
    if (badgeCount != null) {
      Box(
        modifier =
          Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(BagiRataColors.BrandCoral),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (badgeCount > 9) "9+" else badgeCount.toString(),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
      }
    } else if (showStatusDot) {
      Box(
        modifier =
          Modifier
            .padding(2.dp)
            .size(9.dp)
            .clip(CircleShape)
            .background(BagiRataColors.SuccessGreen)
      )
    }
  }
}

@Composable
private fun ModernStepProgressBar(
  currentStep: SplitStep,
  modifier: Modifier = Modifier,
) {
  val steps = SplitStep.mainFlowSteps
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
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
