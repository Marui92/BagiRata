package com.bagirata.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.bagirata.app.R
import com.bagirata.app.data.AiConfig
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.TransactionRecord
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanBillScreen(
  uiState: BagiRataUiState,
  aiConfig: AiConfig,
  onOpenAuth: () -> Unit,
  onOpenUpgrade: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenOrderBook: () -> Unit,
  onOpenHistory: () -> Unit,
  onOpenTripMode: () -> Unit,
  onOpenTransaction: (TransactionRecord) -> Unit,
  onResumeSavedOrderBook: () -> Unit,
  onDiscardOrderBook: () -> Unit,
  onImageSelected: (Uri) -> Unit,
  onStartManual: () -> Unit,
  onLoadDemo: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

  val takePictureLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
      val uri = pendingCameraUri
      if (success && uri != null) {
        onImageSelected(uri)
      }
    }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        val uri = createTempReceiptUri(context)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
      }
    }

  val pickMediaLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onImageSelected(uri)
      }
    }

  fun launchCamera() {
    val hasPermission =
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    if (hasPermission) {
      val uri = createTempReceiptUri(context)
      pendingCameraUri = uri
      takePictureLauncher.launch(uri)
    } else {
      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // 1. Airy Light Brand Hero Card with Transparent Logo (NO dark/black box!)
    Surface(
      shape = RoundedCornerShape(26.dp),
      shadowElevation = 6.dp,
      color = BagiRataColors.SurfaceCard,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(
              Brush.linearGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFF0F9FF), Color(0xFFFFF7ED))
              )
            )
            .padding(horizontal = 20.dp, vertical = 20.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Image(
            painter = painterResource(id = R.drawable.bagirata_logo),
            contentDescription = "BagiRata — Split Bill Jadi Mudah",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth(0.74f).height(64.dp),
          )
          Text(
            text = "Scan struk instan atau rekam pesanan saat makan, lalu kirim tagihan otomatis ke WhatsApp teman.",
            style = MaterialTheme.typography.bodySmall,
            color = BagiRataColors.TextMuted,
            textAlign = TextAlign.Center,
          )
          // Compact AI engine & account status pills inside Hero
          val isAiActive = aiConfig.isConfigured
          val quota = uiState.authSession.quota
          val isCloudQuotaEmpty =
            isAiActive && aiConfig.provider == com.bagirata.app.data.AiProvider.CLOUD && quota != null && quota.remaining <= 0
          val aiPillText =
            when {
              isCloudQuotaEmpty ->
                "Kuota AI Habis • Upgrade Pro"
              isAiActive && aiConfig.provider == com.bagirata.app.data.AiProvider.CLOUD && quota != null ->
                "Cloud AI (${quota.remaining}/${quota.limit}) • ${if (uiState.authSession.user?.isPro == true) "PRO" else "Free"}"
              isAiActive ->
                "${aiConfig.activeProviderLabel} Aktif"
              else ->
                "Mode Offline • Masuk untuk AI"
            }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(50))
                  .background(if (isAiActive && !isCloudQuotaEmpty) BagiRataColors.SuccessBg else BagiRataColors.AmberBg)
                  .clickable(onClick = if (isCloudQuotaEmpty) onOpenUpgrade else onOpenSettings)
                  .padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = if (isAiActive && !isCloudQuotaEmpty) BagiRataColors.SuccessGreen else BagiRataColors.AmberWarn,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = aiPillText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isAiActive && !isCloudQuotaEmpty) BagiRataColors.SuccessGreen else BagiRataColors.AmberWarn,
                maxLines = 1,
                softWrap = false,
              )
            }

            if (!uiState.authSession.isLoggedIn) {
              Row(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(50))
                    .background(BagiRataColors.EmeraldDeep)
                    .clickable(onClick = onOpenAuth)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Masuk / Sync",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.EmeraldPrimary,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }
      }
    }

    // Active Order Book or Saved Draft Banner (shown only when relevant)
    if (uiState.hasActiveOrderBook) {
      Surface(
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 4.dp,
        color = BagiRataColors.BrandCoralSoft,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(BagiRataColors.BrandCoral),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Order Book Aktif (${uiState.bookedOrders.size} pesanan)",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = BagiRataColors.TextPrimary,
            )
            Text(
              text = "${uiState.people.size} peserta • Scan struk untuk auto-mapping",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.TextMuted,
            )
          }
          TextButton(onClick = onOpenOrderBook) {
            Text("Edit", color = BagiRataColors.BrandCoral, fontWeight = FontWeight.Bold)
          }
          IconButton(onClick = onDiscardOrderBook, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus", tint = BagiRataColors.ErrorSoft, modifier = Modifier.size(18.dp))
          }
        }
      }
    } else if (uiState.savedDraftSession != null) {
      val draft = uiState.savedDraftSession
      Surface(
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 4.dp,
        color = BagiRataColors.EmeraldDeep,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier = Modifier.size(38.dp).clip(CircleShape).background(BagiRataColors.EmeraldPrimary),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Lanjutkan: ${draft.billTitle}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = BagiRataColors.TextPrimary,
            )
            Text(
              text = "${draft.bookedOrders.size} pesanan • ${draft.people.size} peserta tersimpan",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.BrandBlueDeep,
            )
          }
          TextButton(onClick = onResumeSavedOrderBook) {
            Text("Buka", color = BagiRataColors.EmeraldPrimary, fontWeight = FontWeight.Bold)
          }
          IconButton(onClick = onDiscardOrderBook, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus", tint = BagiRataColors.ErrorSoft, modifier = Modifier.size(18.dp))
          }
        }
      }
    }

    // 2. Primary Action Bento Grid
    if (uiState.isScanning) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 6.dp,
        color = BagiRataColors.SurfaceCard,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          CircularProgressIndicator(color = BagiRataColors.EmeraldPrimary)
          Text(
            text = "Menganalisis struk belanja...",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BagiRataColors.TextPrimary,
          )
        }
      }
    } else {
      // Featured Gradient CTA: Scan Struk Sekarang
      Surface(
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 10.dp,
        color = BagiRataColors.EmeraldPrimary,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable { launchCamera() },
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(
                Brush.linearGradient(
                  colors = listOf(Color(0xFF0EA5E9), Color(0xFF0284C7), Color(0xFF0369A1))
                )
              )
              .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(52.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(Color.White.copy(alpha = 0.2f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                Icons.Default.CameraAlt,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp),
              )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(
                text = "Foto Struk Sekarang",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
              )
              Text(
                text = "Scan otomatis item, pajak & total struk",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.88f),
              )
            }
            Box(
              modifier =
                Modifier
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.22f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      // 2-Column Modern Bento Action Row (Galeri + Book & Audio)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        BentoActionCard(
          title = "Dari Galeri",
          subtitle = "Pilih foto struk",
          icon = Icons.Default.PhotoLibrary,
          iconBg = Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF0284C7))),
          cardBg = Brush.verticalGradient(listOf(Color.White, Color(0xFFF5FAFF))),
          badgeText = null,
          onClick = {
            pickMediaLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          modifier = Modifier.weight(1f),
        )

        BentoActionCard(
          title = if (uiState.hasActiveOrderBook) "Order Book" else "Book & Audio",
          subtitle = "Rekam saat pesan",
          icon = Icons.Default.Mic,
          iconBg = Brush.linearGradient(listOf(BagiRataColors.BrandCoral, BagiRataColors.BrandCoralEnd)),
          cardBg = Brush.verticalGradient(listOf(Color.White, BagiRataColors.BrandCoralSoft)),
          badgeText = "AI",
          onClick = onOpenOrderBook,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // 3. Financial Overview Summary Widget (Elevated, Zero Wireframe Feel)
    val overview = uiState.transactionOverview
    Surface(
      shape = RoundedCornerShape(24.dp),
      shadowElevation = 5.dp,
      color = BagiRataColors.SurfaceCard,
      modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable(onClick = onOpenHistory),
    ) {
      Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(34.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(BagiRataColors.EmeraldDeep),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                Icons.Default.History,
                contentDescription = null,
                tint = BagiRataColors.EmeraldPrimary,
                modifier = Modifier.size(18.dp),
              )
            }
            Column {
              Text(
                text = "Overview Transaksi",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = BagiRataColors.TextPrimary,
              )
              Text(
                text =
                  if (overview.totalTransactions == 0) {
                    "Riwayat patungan tersimpan otomatis"
                  } else {
                    "Bulan ini: ${overview.thisMonthTransactions} struk"
                  },
                style = MaterialTheme.typography.labelSmall,
                color = BagiRataColors.TextMuted,
              )
            }
          }

          Row(
            modifier =
              Modifier
                .clip(RoundedCornerShape(50))
                .background(BagiRataColors.EmeraldDeep)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Riwayat",
              style = MaterialTheme.typography.labelSmall,
              color = BagiRataColors.EmeraldPrimary,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
              Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = null,
              tint = BagiRataColors.EmeraldPrimary,
              modifier = Modifier.size(13.dp),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HomeMetricTile(
            label = "Total Patungan",
            value = Formatters.formatRupiah(overview.totalNominal),
            bgColor = Color(0xFFF0F9FF),
            valueColor = BagiRataColors.EmeraldPrimary,
            modifier = Modifier.weight(1.35f),
          )
          HomeMetricTile(
            label = "Belum Lunas",
            value = Formatters.formatRupiah(overview.totalUnpaidNominal),
            bgColor = if (overview.totalUnpaidNominal > 0L) BagiRataColors.BrandCoralSoft else BagiRataColors.SuccessBg,
            valueColor = if (overview.totalUnpaidNominal > 0L) BagiRataColors.BrandCoral else BagiRataColors.SuccessGreen,
            modifier = Modifier.weight(1.35f),
          )
          HomeMetricTile(
            label = "Lunas",
            value = "${overview.totalPaidRecipients}/${overview.totalBillRecipients}",
            bgColor = BagiRataColors.SuccessBg,
            valueColor = BagiRataColors.SuccessGreen,
            modifier = Modifier.weight(0.8f),
          )
        }
      }
    }

    // Recent transactions preview (up to 3 latest bills)
    if (uiState.transactionHistory.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Transaksi Terbaru",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = BagiRataColors.TextPrimary,
          modifier = Modifier.padding(horizontal = 4.dp),
        )
        uiState.transactionHistory.take(3).forEach { rec ->
          Surface(
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 2.dp,
            color = BagiRataColors.SurfaceCard,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onOpenTransaction(rec) },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(rec.billTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary)
                Text(
                  text =
                    if (rec.isAllPaid) "${rec.people.size} orang • Semua Lunas ✓"
                    else "${rec.paidCount}/${rec.people.size} lunas • Sisa ${Formatters.formatRupiah(rec.unpaidAmount)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (rec.isAllPaid) BagiRataColors.SuccessGreen else BagiRataColors.BrandCoral,
                )
              }
              Text(
                text = Formatters.formatRupiah(rec.grandTotal),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = BagiRataColors.EmeraldPrimary,
              )
            }
          }
        }
      }
    }

    // 4. Clean Soft Quick-Action Pills (Mode Trip, Input Manual & Contoh Struk)
    if (!uiState.isScanning) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SoftQuickPill(
          icon = Icons.Default.FlightTakeoff,
          label = "Trip",
          onClick = onOpenTripMode,
          modifier = Modifier.weight(0.9f),
        )
        SoftQuickPill(
          icon = Icons.Default.EditNote,
          label = "Manual",
          onClick = onStartManual,
          modifier = Modifier.weight(1f),
        )
        SoftQuickPill(
          icon = Icons.Default.Science,
          label = "Contoh",
          onClick = onLoadDemo,
          modifier = Modifier.weight(1f),
        )
      }
    }

    if (uiState.scanError != null) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = BagiRataColors.ErrorBg,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = uiState.scanError,
          color = MaterialTheme.colorScheme.onErrorContainer,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium,
          modifier = Modifier.padding(14.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
  }
}

@Composable
private fun BentoActionCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  iconBg: Brush,
  cardBg: Brush,
  badgeText: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    shadowElevation = 5.dp,
    color = BagiRataColors.SurfaceCard,
    modifier = modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick),
  ) {
    Box(
      modifier = Modifier.fillMaxWidth().background(cardBg).padding(16.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Top,
        ) {
          Box(
            modifier =
              Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
          ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
          }

          if (badgeText != null) {
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(50))
                  .background(BagiRataColors.BrandCoral)
                  .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
              Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = BagiRataColors.TextPrimary,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = BagiRataColors.TextMuted,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
private fun HomeMetricTile(
  label: String,
  value: String,
  bgColor: Color,
  valueColor: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(14.dp))
        .background(bgColor)
        .padding(horizontal = 10.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = BagiRataColors.TextMuted, maxLines = 1)
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.ExtraBold,
      color = valueColor,
      maxLines = 1,
    )
  }
}

@Composable
private fun SoftQuickPill(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = BagiRataColors.SurfaceCard,
    shadowElevation = 2.dp,
    modifier = modifier.height(48.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(icon, contentDescription = null, tint = BagiRataColors.TextMuted, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = BagiRataColors.TextPrimary,
      )
    }
  }
}

private fun createTempReceiptUri(context: Context): Uri {
  val imagesDir = File(context.cacheDir, "images").apply { mkdirs() }
  val imageFile = File.createTempFile("receipt_", ".jpg", imagesDir)
  return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
}
