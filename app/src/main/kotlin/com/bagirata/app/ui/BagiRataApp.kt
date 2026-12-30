package com.bagirata.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bagirata.app.data.ApiKeyStore
import com.bagirata.app.ui.screens.MappingScreen
import com.bagirata.app.ui.screens.ReviewItemsScreen
import com.bagirata.app.ui.screens.ScanBillScreen
import com.bagirata.app.ui.screens.SendWhatsAppScreen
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

  fun navigateBack() {
    when (uiState.currentStep) {
      SplitStep.SCAN -> Unit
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
      Column(
        modifier =
          Modifier.background(
            Brush.verticalGradient(
              colors = listOf(BagiRataColors.SurfaceCard, BagiRataColors.Background)
            )
          )
      ) {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
          title = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "BagiRata",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = BagiRataColors.TextPrimary,
              )
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(50))
                    .background(BagiRataColors.EmeraldPrimary.copy(alpha = 0.14f))
                    .border(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
              ) {
                Text(
                  text = uiState.currentStep.title,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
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
            IconButton(onClick = { showSettingsDialog = true }) {
              Icon(
                Icons.Default.Settings,
                contentDescription = "Pengaturan API Key",
                tint = if (hasGeminiKey) BagiRataColors.EmeraldPrimary else BagiRataColors.TextMuted,
              )
            }
          },
        )

        StepIndicatorRow(
          currentStep = uiState.currentStep,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        )
      }
    },
  ) { innerPadding ->
    val contentModifier = Modifier.fillMaxSize().padding(innerPadding)
    when (uiState.currentStep) {
      SplitStep.SCAN ->
        ScanBillScreen(
          uiState = uiState,
          hasGeminiKey = hasGeminiKey,
          onOpenSettings = { showSettingsDialog = true },
          onImageSelected = { uri -> viewModel.scanReceiptImage(context, uri) },
          onStartManual = { viewModel.startManualBill() },
          onLoadDemo = { viewModel.loadDemoReceipt() },
          modifier = contentModifier,
        )

      SplitStep.REVIEW_ITEMS ->
        ReviewItemsScreen(
          uiState = uiState,
          onUpdateBillTitle = viewModel::updateBillTitle,
          onAddItem = viewModel::addItem,
          onUpdateItem = viewModel::updateItem,
          onDeleteItem = viewModel::deleteItem,
          onUpdateExtras = viewModel::updateExtras,
          onNext = { viewModel.goToStep(SplitStep.MAPPING) },
          modifier = contentModifier,
        )

      SplitStep.MAPPING ->
        MappingScreen(
          uiState = uiState,
          onAddPerson = viewModel::addPerson,
          onRemovePerson = viewModel::removePerson,
          onToggleAssignee = viewModel::toggleItemAssignee,
          onSplitAllEqually = viewModel::splitAllEqually,
          onNext = { viewModel.goToStep(SplitStep.SEND_WHATSAPP) },
          modifier = contentModifier,
        )

      SplitStep.SEND_WHATSAPP ->
        SendWhatsAppScreen(
          uiState = uiState,
          onMarkSent = viewModel::markPersonSent,
          onResetAll = viewModel::resetAll,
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
    title = { Text("Pengaturan Gemini AI", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Masukkan Gemini API Key dari Google AI Studio (aistudio.google.com/apikey) untuk scan struk dengan akurasi AI. Kosongkan untuk memakai OCR offline.",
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
    SplitStep.entries.forEach { step ->
      val isActive = step == currentStep
      val isCompleted = step.stepNumber < currentStep.stepNumber
      val pillColor =
        when {
          isActive -> BagiRataColors.EmeraldPrimary.copy(alpha = 0.16f)
          isCompleted -> BagiRataColors.EmeraldPrimary.copy(alpha = 0.08f)
          else -> BagiRataColors.SurfaceElevated
        }
      val borderColor =
        when {
          isActive -> BagiRataColors.EmeraldPrimary
          isCompleted -> BagiRataColors.EmeraldPrimary.copy(alpha = 0.45f)
          else -> BagiRataColors.BorderSubtle
        }
      val textColor =
        when {
          isActive || isCompleted -> BagiRataColors.EmeraldPrimary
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
              .background(if (isActive || isCompleted) BagiRataColors.EmeraldPrimary else BagiRataColors.BorderSubtle),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = step.stepNumber.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isActive || isCompleted) BagiRataColors.Background else BagiRataColors.TextPrimary,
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
