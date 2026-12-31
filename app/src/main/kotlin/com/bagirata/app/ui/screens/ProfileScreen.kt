package com.bagirata.app.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bagirata.app.data.AiConfig
import com.bagirata.app.data.AiProvider
import com.bagirata.app.model.WhatsAppNarrativeMode
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import com.bagirata.app.whatsapp.WhatsAppSender
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
  uiState: BagiRataUiState,
  onAddPaymentAccount: (provider: String, number: String, holder: String) -> Unit,
  onTogglePaymentAccount: (accountId: String) -> Unit,
  onDeletePaymentAccount: (accountId: String) -> Unit,
  onSetIncludePaymentInWa: (Boolean) -> Unit,
  onSaveQrisImage: (Uri) -> Unit,
  onClearQrisImage: () -> Unit,
  onGetShareableQrisUri: () -> Uri?,
  aiConfig: AiConfig,
  onSaveAiConfig: (AiConfig) -> Unit,
  onSwitchToCloudAi: () -> Unit,
  onOpenAuth: () -> Unit,
  onOpenUpgrade: () -> Unit,
  onSyncNow: () -> Unit,
  onLogout: () -> Unit,
  onUpdateAccountProfile: (name: String, currentPassword: String?, newPassword: String?, onResult: (Boolean, String) -> Unit) -> Unit,
  onDeleteAccount: (onResult: (Boolean, String) -> Unit) -> Unit,
  onSaveServerSettings: (backendUrl: String, googleWebClientId: String) -> Unit,
  onSetDefaultNarrativeMode: (WhatsAppNarrativeMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showAddAccountDialog by remember { mutableStateOf(false) }
  var showEditAccountDialog by remember { mutableStateOf(false) }
  var showDeleteAccountDialog by remember { mutableStateOf(false) }
  var showAdvancedOptions by remember { mutableStateOf(false) }
  var selectedProvider by remember(aiConfig.provider) { mutableStateOf(aiConfig.provider) }
  var geminiKeyInput by remember(aiConfig.geminiApiKey) { mutableStateOf(aiConfig.geminiApiKey) }
  var openRouterKeyInput by remember(aiConfig.openRouterApiKey) { mutableStateOf(aiConfig.openRouterApiKey) }
  var openRouterModelInput by remember(aiConfig.openRouterModel) { mutableStateOf(aiConfig.effectiveOpenRouterModel) }
  var backendUrlInput by remember(uiState.authSession.backendUrl) { mutableStateOf(uiState.authSession.effectiveBackendUrl) }
  var googleClientIdInput by remember(uiState.authSession.googleWebClientId) { mutableStateOf(uiState.authSession.effectiveGoogleWebClientId) }

  val qrisPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onSaveQrisImage(uri)
    }

  val qrisBitmap =
    remember(uiState.paymentProfile.qrisImagePath) {
      uiState.paymentProfile.qrisImagePath?.let { path ->
        runCatching { if (File(path).exists()) BitmapFactory.decodeFile(path) else null }.getOrNull()
      }
    }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // 0. Akun, Cloud Sync & Kuota AI
    item {
      val session = uiState.authSession
      val user = session.user
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(BagiRataColors.EmeraldDeep),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = if (user != null) Icons.Default.CloudDone else Icons.Default.AccountCircle,
                contentDescription = null,
                tint = BagiRataColors.EmeraldPrimary,
                modifier = Modifier.size(24.dp),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = user?.name ?: "Mode Tamu (Guest)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = BagiRataColors.TextPrimary,
              )
              Text(
                text = user?.email ?: "Masuk untuk Cloud Sync & kuota AI gratis",
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.TextMuted,
              )
            }
            if (user != null) {
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(50))
                    .background(BagiRataColors.SuccessBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Text(
                  text = user.plan.uppercase(),
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.SuccessGreen,
                )
              }
            }
          }

          if (user == null) {
            Button(
              onClick = onOpenAuth,
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Masuk / Daftar Akun BagiRata", fontWeight = FontWeight.Bold)
            }
          } else {
            val quota = session.quota
            if (quota != null) {
              val progress = (quota.used.toFloat() / quota.limit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(BagiRataColors.SurfaceElevated)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = "Kuota Cloud AI Harian",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = BagiRataColors.TextPrimary,
                  )
                  Text(
                    text = "${quota.remaining} / ${quota.limit} tersisa",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (quota.remaining > 0) BagiRataColors.SuccessGreen else BagiRataColors.ErrorSoft,
                  )
                }
                LinearProgressIndicator(
                  progress = { progress },
                  modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                  color = if (quota.remaining > 0) BagiRataColors.EmeraldPrimary else BagiRataColors.ErrorSoft,
                  trackColor = BagiRataColors.BorderSubtle,
                )
              }
            }

            Button(
              onClick = onOpenUpgrade,
              shape = RoundedCornerShape(14.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = if (user.isPro) BagiRataColors.BrandCoralSoft else BagiRataColors.BrandCoral,
                  contentColor = if (user.isPro) BagiRataColors.BrandCoral else Color.White,
                ),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Default.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (user.isPro) "Kelola Langganan BagiRata Pro" else "Upgrade ke BagiRata Pro (300/hari)",
                fontWeight = FontWeight.Bold,
              )
            }

            if (!uiState.syncMessage.isNullOrBlank()) {
              Text(
                text = uiState.syncMessage,
                style = MaterialTheme.typography.labelSmall,
                color = BagiRataColors.EmeraldPrimary,
                fontWeight = FontWeight.SemiBold,
              )
            } else if (!session.lastSyncedAt.isNullOrBlank()) {
              Text(
                text = "Terakhir sinkron: ${session.lastSyncedAt.take(19).replace('T', ' ')}",
                style = MaterialTheme.typography.labelSmall,
                color = BagiRataColors.TextMuted,
              )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = onSyncNow,
                enabled = !uiState.isSyncing,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
                modifier = Modifier.weight(1f),
              ) {
                if (uiState.isSyncing) {
                  CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Menyinkronkan...", fontWeight = FontWeight.Bold)
                } else {
                  Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Sinkronkan", fontWeight = FontWeight.Bold)
                }
              }
              OutlinedButton(
                onClick = onLogout,
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Keluar", tint = BagiRataColors.ErrorSoft, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Keluar", color = BagiRataColors.ErrorSoft, fontWeight = FontWeight.SemiBold)
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TextButton(onClick = { showEditAccountDialog = true }) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Edit Profil / Password", style = MaterialTheme.typography.labelMedium)
              }
              TextButton(onClick = { showDeleteAccountDialog = true }) {
                Text("Hapus Akun", style = MaterialTheme.typography.labelMedium, color = BagiRataColors.ErrorSoft)
              }
            }
          }
        }
      }
    }

    // 1. Rekening & E-Wallet Penerima
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(BagiRataColors.EmeraldDeep),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = BagiRataColors.EmeraldPrimary, modifier = Modifier.size(20.dp))
              }
              Column {
                Text("Rekening & E-Wallet Saya", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary)
                Text("Otomatis dilampirkan di pesan tagihan WA", style = MaterialTheme.typography.bodySmall, color = BagiRataColors.TextMuted)
              }
            }
          }

          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BagiRataColors.SurfaceElevated)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Sertakan info transfer di pesan WA",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
              color = BagiRataColors.TextPrimary,
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = uiState.paymentProfile.includeInWhatsApp,
              onCheckedChange = onSetIncludePaymentInWa,
            )
          }

          if (uiState.paymentProfile.accounts.isEmpty()) {
            Text(
              text = "Belum ada rekening tersimpan. Tambahkan BCA, Mandiri, GoPay, OVO, SeaBank, dll. agar teman langsung tahu transfer ke mana.",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.TextMuted,
            )
          } else {
            uiState.paymentProfile.accounts.forEach { acc ->
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (acc.isEnabled) BagiRataColors.EmeraldDeep.copy(alpha = 0.5f) else BagiRataColors.SurfaceElevated)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = acc.isEnabled,
                  onCheckedChange = { onTogglePaymentAccount(acc.id) },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${acc.provider} • ${acc.accountNumber}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = BagiRataColors.TextPrimary,
                  )
                  if (acc.accountHolder.isNotBlank()) {
                    Text(
                      text = "a.n. ${acc.accountHolder}",
                      style = MaterialTheme.typography.bodySmall,
                      color = BagiRataColors.TextMuted,
                    )
                  }
                }
                IconButton(onClick = { onDeletePaymentAccount(acc.id) }, modifier = Modifier.size(32.dp)) {
                  Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus", tint = BagiRataColors.ErrorSoft, modifier = Modifier.size(18.dp))
                }
              }
            }
          }

          Button(
            onClick = { showAddAccountDialog = true },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Tambah Rekening / E-Wallet", fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    // 2. Foto QRIS Pribadi
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
              modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(BagiRataColors.BrandCoralSoft),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Default.QrCode2, contentDescription = null, tint = BagiRataColors.BrandCoral, modifier = Modifier.size(22.dp))
            }
            Column {
              Text("QRIS Pribadi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary)
              Text("Simpan gambar QRIS agar mudah dibagikan saat patungan", style = MaterialTheme.typography.bodySmall, color = BagiRataColors.TextMuted)
            }
          }

          if (qrisBitmap != null) {
            Image(
              bitmap = qrisBitmap.asImageBitmap(),
              contentDescription = "QRIS Saya",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp)).background(BagiRataColors.SurfaceElevated),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = {
                  val uri = onGetShareableQrisUri()
                  if (uri != null) {
                    WhatsAppSender.shareSummary(context, "Ini QRIS untuk transfer patungan BagiRata ya 🙏", uri)
                  }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.SuccessGreen, contentColor = Color.White),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Bagikan QRIS", fontWeight = FontWeight.Bold)
              }
              OutlinedButton(
                onClick = onClearQrisImage,
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus QRIS", tint = BagiRataColors.ErrorSoft, modifier = Modifier.size(18.dp))
              }
            }
          } else {
            OutlinedButton(
              onClick = { qrisPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Upload Foto QRIS dari Galeri", fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
    }

    // 3. Catatan WA & Status AI (Tampilan Bersih — tanpa input teknis)
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
              modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(BagiRataColors.SuccessBg),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BagiRataColors.SuccessGreen, modifier = Modifier.size(20.dp))
            }
            Column {
              Text("AI & Catatan WhatsApp", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary)
              Text(
                text =
                  if (aiConfig.isConfigured) {
                    "Mesin AI aktif: ${aiConfig.activeProviderLabel}"
                  } else {
                    "Mode Offline • Masuk ke akun untuk aktifkan Cloud AI gratis"
                  },
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.TextMuted,
              )
            }
          }

          if (uiState.authSession.isLoggedIn && aiConfig.provider != AiProvider.CLOUD) {
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(BagiRataColors.EmeraldDeep.copy(alpha = 0.7f))
                  .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Saat ini Anda memakai API Key pribadi (${aiConfig.activeProviderLabel}). Beralih ke BagiRata Cloud AI agar memakai kuota akun Anda tanpa membebani kuota pribadi.",
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.TextPrimary,
              )
              Button(
                onClick = {
                  onSwitchToCloudAi()
                  Toast.makeText(context, "Beralih ke BagiRata Cloud AI", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Aktifkan BagiRata Cloud AI", fontWeight = FontWeight.Bold)
              }
            }
          }

          Text(
            text = "Gaya Catatan WA Default:",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = BagiRataColors.TextPrimary,
          )
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            WhatsAppNarrativeMode.entries.forEach { mode ->
              FilterChip(
                selected = uiState.defaultNarrativeMode == mode,
                onClick = { onSetDefaultNarrativeMode(mode) },
                label = { Text("${mode.emoji} ${mode.label}", style = MaterialTheme.typography.labelSmall) },
              )
            }
          }
        }
      }
    }

    // 4. Opsi Lanjutan (Tersembunyi default: BYOK API Key Pribadi & Pengaturan Server)
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { showAdvancedOptions = !showAdvancedOptions }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(BagiRataColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = BagiRataColors.TextMuted, modifier = Modifier.size(18.dp))
              }
              Column {
                Text(
                  text = "Opsi Lanjutan (API Key Pribadi)",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.TextPrimary,
                )
                Text(
                  text = "Opsional untuk power user (BYOK Gemini / OpenRouter & Server)",
                  style = MaterialTheme.typography.labelSmall,
                  color = BagiRataColors.TextMuted,
                )
              }
            }
            Icon(
              imageVector = if (showAdvancedOptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
              contentDescription = null,
              tint = BagiRataColors.TextMuted,
            )
          }

          if (showAdvancedOptions) {
            HorizontalDivider(color = BagiRataColors.BorderSubtle)

            Text(
              text = "Provider AI Aktif:",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = BagiRataColors.TextPrimary,
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              AiProvider.entries.forEach { provider ->
                FilterChip(
                  selected = selectedProvider == provider,
                  onClick = { selectedProvider = provider },
                  label = {
                    Text(
                      text = provider.displayName,
                      fontWeight = if (selectedProvider == provider) FontWeight.Bold else FontWeight.Medium,
                    )
                  },
                )
              }
            }

            if (selectedProvider == AiProvider.CLOUD) {
              Text(
                text =
                  if (uiState.authSession.isLoggedIn) {
                    "Menggunakan server BagiRata Cloud dengan kuota akun Anda — tidak perlu mengisi API Key pribadi."
                  } else {
                    "Masuk ke akun BagiRata di bagian atas untuk mengaktifkan BagiRata Cloud AI."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = if (uiState.authSession.isLoggedIn) BagiRataColors.TextMuted else BagiRataColors.AmberWarn,
              )
            } else if (selectedProvider == AiProvider.GEMINI) {
              OutlinedTextField(
                value = geminiKeyInput,
                onValueChange = { geminiKeyInput = it },
                label = { Text("Gemini API Key (Google AI Studio)") },
                placeholder = { Text("AIza...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              )
            } else {
              OutlinedTextField(
                value = openRouterKeyInput,
                onValueChange = { openRouterKeyInput = it },
                label = { Text("OpenRouter API Key") },
                placeholder = { Text("sk-or-v1-...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              )
              OutlinedTextField(
                value = openRouterModelInput,
                onValueChange = { openRouterModelInput = it },
                label = { Text("Model OpenRouter") },
                placeholder = { Text(AiConfig.DEFAULT_OPENROUTER_MODEL) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              )
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AiConfig.RECOMMENDED_OPENROUTER_MODELS.forEach { modelSlug ->
                  FilterChip(
                    selected = openRouterModelInput.trim().equals(modelSlug, ignoreCase = true),
                    onClick = { openRouterModelInput = modelSlug },
                    label = { Text(modelSlug.substringAfter("/"), style = MaterialTheme.typography.labelSmall) },
                  )
                }
              }
            }

            Button(
              onClick = {
                val updated =
                  AiConfig(
                    provider = selectedProvider,
                    geminiApiKey = geminiKeyInput.trim(),
                    openRouterApiKey = openRouterKeyInput.trim(),
                    openRouterModel = openRouterModelInput.trim().ifBlank { AiConfig.DEFAULT_OPENROUTER_MODEL },
                    cloudAuthToken = uiState.authSession.token,
                    cloudBackendUrl = uiState.authSession.effectiveBackendUrl,
                  )
                onSaveAiConfig(updated)
                val msg =
                  if (updated.isConfigured) "Pengaturan ${updated.activeProviderLabel} tersimpan"
                  else if (selectedProvider == AiProvider.CLOUD) "Login dulu agar BagiRata Cloud AI aktif"
                  else "API Key kosong — aplikasi menggunakan Mode Offline"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
              },
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Simpan Provider AI", fontWeight = FontWeight.Bold)
            }

            HorizontalDivider(color = BagiRataColors.BorderSubtle)

            OutlinedTextField(
              value = backendUrlInput,
              onValueChange = { backendUrlInput = it },
              label = { Text("URL Backend Vercel") },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = googleClientIdInput,
              onValueChange = { googleClientIdInput = it },
              label = { Text("Google Web Client ID") },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
              onClick = {
                onSaveServerSettings(backendUrlInput, googleClientIdInput)
                Toast.makeText(context, "Pengaturan server tersimpan", Toast.LENGTH_SHORT).show()
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Simpan Pengaturan Server", fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
    }
  }

  if (showAddAccountDialog) {
    AddPaymentAccountDialog(
      onDismiss = { showAddAccountDialog = false },
      onAdd = { provider, number, holder ->
        onAddPaymentAccount(provider, number, holder)
        showAddAccountDialog = false
      },
    )
  }

  if (showEditAccountDialog && uiState.authSession.user != null) {
    EditAccountDialog(
      initialName = uiState.authSession.user.name,
      onDismiss = { showEditAccountDialog = false },
      onSave = { newName, curPwd, newPwd ->
        onUpdateAccountProfile(newName, curPwd, newPwd) { ok, msg ->
          Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
          if (ok) showEditAccountDialog = false
        }
      },
    )
  }

  if (showDeleteAccountDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteAccountDialog = false },
      containerColor = BagiRataColors.SurfaceCard,
      title = { Text("Hapus Akun Permanen?", fontWeight = FontWeight.Bold, color = BagiRataColors.ErrorSoft) },
      text = {
        Text(
          text = "Akun BagiRata, data Cloud Sync, dan riwayat langganan Anda di server akan dihapus permanen. Tindakan ini tidak dapat dibatalkan.",
          style = MaterialTheme.typography.bodyMedium,
          color = BagiRataColors.TextMuted,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteAccountDialog = false
            onDeleteAccount { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() }
          },
          colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.ErrorSoft, contentColor = Color.White),
        ) {
          Text("Ya, Hapus Akun", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteAccountDialog = false }) { Text("Batal") }
      },
    )
  }
}

@Composable
private fun EditAccountDialog(
  initialName: String,
  onDismiss: () -> Unit,
  onSave: (name: String, currentPassword: String?, newPassword: String?) -> Unit,
) {
  var name by remember { mutableStateOf(initialName) }
  var currentPassword by remember { mutableStateOf("") }
  var newPassword by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text("Edit Profil & Password", fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nama Lengkap") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = currentPassword,
          onValueChange = { currentPassword = it },
          label = { Text("Password Saat Ini (opsional)") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = newPassword,
          onValueChange = { newPassword = it },
          label = { Text("Password Baru (min. 6 karakter)") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            name.trim(),
            currentPassword.takeIf { it.isNotBlank() },
            newPassword.takeIf { it.isNotBlank() },
          )
        },
        enabled = name.trim().length >= 2 && (newPassword.isBlank() || newPassword.length >= 6),
      ) {
        Text("Simpan", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddPaymentAccountDialog(
  onDismiss: () -> Unit,
  onAdd: (provider: String, number: String, holder: String) -> Unit,
) {
  val presets = listOf("BCA", "Mandiri", "BRI", "BNI", "SeaBank", "Jago", "GoPay", "OVO", "DANA")
  var provider by remember { mutableStateOf("BCA") }
  var accountNumber by remember { mutableStateOf("") }
  var accountHolder by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text("Tambah Rekening / E-Wallet", fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          presets.forEach { p ->
            FilterChip(
              selected = provider == p,
              onClick = { provider = p },
              label = { Text(p, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        OutlinedTextField(
          value = provider,
          onValueChange = { provider = it },
          label = { Text("Bank / E-Wallet") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = accountNumber,
          onValueChange = { accountNumber = it },
          label = { Text("Nomor Rekening / HP E-Wallet") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = accountHolder,
          onValueChange = { accountHolder = it },
          label = { Text("Atas Nama (Opsional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (provider.isNotBlank() && accountNumber.isNotBlank()) {
            onAdd(provider, accountNumber, accountHolder)
          }
        }
      ) { Text("Simpan") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Batal") }
    },
  )
}
