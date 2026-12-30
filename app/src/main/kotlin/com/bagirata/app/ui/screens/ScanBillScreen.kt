package com.bagirata.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.bagirata.app.R
import com.bagirata.app.model.Formatters
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import java.io.File

@Composable
fun ScanBillScreen(
  uiState: BagiRataUiState,
  hasGeminiKey: Boolean,
  onOpenSettings: () -> Unit,
  onOpenOrderBook: () -> Unit,
  onOpenHistory: () -> Unit,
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
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Active Order Book banner (or persisted draft from earlier meal)
    if (uiState.hasActiveOrderBook) {
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.EmeraldDeep),
        border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(Icons.Default.Mic, contentDescription = null, tint = BagiRataColors.EmeraldPrimary)
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Order Book Aktif (${uiState.bookedOrders.size} pesanan • ${uiState.people.size} orang)",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = BagiRataColors.EmeraldPrimary,
            )
            Text(
              text = "Scan struk di bawah — menu akan otomatis di-mapping dari rekaman pesanan.",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.TextPrimary,
            )
          }
          TextButton(onClick = onOpenOrderBook) {
            Text("Edit", color = BagiRataColors.EmeraldPrimary, fontWeight = FontWeight.Bold)
          }
          IconButton(onClick = onDiscardOrderBook, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Order Book", tint = BagiRataColors.ErrorSoft)
          }
        }
      }
    } else if (uiState.savedDraftSession != null) {
      val draft = uiState.savedDraftSession
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
        border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(Icons.Default.Mic, contentDescription = null, tint = BagiRataColors.EmeraldPrimary)
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Lanjutkan Order Book: ${draft.billTitle}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = BagiRataColors.TextPrimary,
            )
            Text(
              text = "${draft.bookedOrders.size} pesanan • ${draft.people.size} peserta tersimpan",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.CyanAccent,
            )
          }
          TextButton(onClick = onResumeSavedOrderBook) {
            Text("Buka", color = BagiRataColors.EmeraldPrimary, fontWeight = FontWeight.Bold)
          }
          IconButton(onClick = onDiscardOrderBook, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Draft", tint = BagiRataColors.ErrorSoft)
          }
        }
      }
    }

    // Brand Hero Card featuring LOGO.png
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(22.dp))
          .background(BagiRataColors.LogoNavy)
          .border(
            1.5.dp,
            Brush.linearGradient(
              listOf(
                BagiRataColors.EmeraldPrimary,
                BagiRataColors.BrandCoral,
              )
            ),
            RoundedCornerShape(22.dp),
          )
          .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.bagirata_logo),
          contentDescription = "BagiRata — Split Bill Jadi Mudah",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxWidth().height(92.dp),
        )
        Text(
          text = "Scan struk instan atau rekam pesanan pakai audio, lalu kirim rincian patungan langsung ke WhatsApp teman.",
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFFCBD5E1),
          textAlign = TextAlign.Center,
        )
      }
    }

    // Overview Summary Transaksi Card (always visible on Home for quick glance + 1-tap History)
    val overview = uiState.transactionOverview
    Card(
      colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
      border = BorderStroke(1.dp, BagiRataColors.BorderSubtle),
      shape = RoundedCornerShape(18.dp),
      modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenHistory),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(32.dp)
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
            Text(
              text = "Overview Transaksi",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = BagiRataColors.TextPrimary,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "Lihat Riwayat",
              style = MaterialTheme.typography.labelMedium,
              color = BagiRataColors.EmeraldPrimary,
              fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
              Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = null,
              tint = BagiRataColors.EmeraldPrimary,
              modifier = Modifier.size(15.dp),
            )
          }
        }

        if (overview.totalTransactions == 0) {
          Text(
            text = "Belum ada transaksi tersimpan. Selesaikan split bill pertamamu untuk melihat ringkasan pengeluaran & riwayat.",
            style = MaterialTheme.typography.bodySmall,
            color = BagiRataColors.TextMuted,
          )
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            HomeOverviewChip(
              label = "Total Patungan",
              value = Formatters.formatRupiah(overview.totalNominal),
              valueColor = BagiRataColors.EmeraldPrimary,
              modifier = Modifier.weight(1.4f),
            )
            HomeOverviewChip(
              label = "Transaksi",
              value = "${overview.totalTransactions} struk",
              valueColor = BagiRataColors.TextPrimary,
              modifier = Modifier.weight(0.9f),
            )
            HomeOverviewChip(
              label = "WA Terkirim",
              value = "${overview.totalSentRecipients}/${overview.totalBillRecipients}",
              valueColor = BagiRataColors.SuccessGreen,
              modifier = Modifier.weight(0.9f),
            )
          }
        }
      }
    }

    // AI/Offline mode status bar
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(BagiRataColors.SurfaceCard)
          .border(
            1.dp,
            if (hasGeminiKey) BagiRataColors.SuccessGreen.copy(alpha = 0.4f) else BagiRataColors.BorderSubtle,
            RoundedCornerShape(12.dp),
          )
          .clickable(onClick = onOpenSettings)
          .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Default.AutoAwesome,
        contentDescription = null,
        tint = if (hasGeminiKey) BagiRataColors.SuccessGreen else BagiRataColors.BrandCoral,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text =
          if (hasGeminiKey) {
            "Mode: Gemini AI Vision & Audio (Aktif) • Ketuk untuk ubah"
          } else {
            "Mode: Offline • Ketuk untuk set Gemini API Key"
          },
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        color = if (hasGeminiKey) BagiRataColors.SuccessGreen else BagiRataColors.TextMuted,
      )
    }

    if (uiState.isScanning) {
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
        border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(28.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          CircularProgressIndicator(color = BagiRataColors.EmeraldPrimary)
          Text(
            text = "Menganalisis struk belanja...",
            style = MaterialTheme.typography.titleMedium,
            color = BagiRataColors.TextPrimary,
          )
        }
      }
    } else {
      Button(
        onClick = { launchCamera() },
        shape = RoundedCornerShape(16.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = BagiRataColors.EmeraldPrimary,
            contentColor = BagiRataColors.OnPrimary,
          ),
        modifier = Modifier.fillMaxWidth().height(56.dp),
      ) {
        Icon(Icons.Default.CameraAlt, contentDescription = null)
        Spacer(modifier = Modifier.width(10.dp))
        Text("Foto Struk Sekarang", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      }

      OutlinedButton(
        onClick = {
          pickMediaLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.45f)),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = BagiRataColors.SurfaceCard, contentColor = BagiRataColors.EmeraldPrimary),
        modifier = Modifier.fillMaxWidth().height(52.dp),
      ) {
        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
        Spacer(modifier = Modifier.width(10.dp))
        Text("Pilih Foto Struk dari Galeri", fontWeight = FontWeight.SemiBold)
      }

      // Optional Pre-Bill Audio Order Book entry
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
        border = BorderStroke(1.dp, BagiRataColors.BrandCoral.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenOrderBook),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(BagiRataColors.BrandCoral.copy(alpha = 0.14f))
                .border(1.dp, BagiRataColors.BrandCoral.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.Mic, contentDescription = null, tint = BagiRataColors.BrandCoral)
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (uiState.hasActiveOrderBook) "Kelola Order Book & Audio" else "Book Pesanan & Rekam Audio",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = BagiRataColors.TextPrimary,
            )
            Text(
              text = "Opsional • Rekam pesanan saat pesan, lalu auto-mapping saat bill keluar",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.TextMuted,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedButton(
          onClick = onStartManual,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, BagiRataColors.BorderSubtle),
          colors = ButtonDefaults.outlinedButtonColors(containerColor = BagiRataColors.SurfaceCard, contentColor = BagiRataColors.TextPrimary),
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Input Manual")
        }

        OutlinedButton(
          onClick = onLoadDemo,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, BagiRataColors.BorderSubtle),
          colors = ButtonDefaults.outlinedButtonColors(containerColor = BagiRataColors.SurfaceCard, contentColor = BagiRataColors.TextPrimary),
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Contoh Struk")
        }
      }
    }

    if (uiState.scanError != null) {
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.ErrorBg),
        border = BorderStroke(1.dp, BagiRataColors.ErrorSoft.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = uiState.scanError,
          color = MaterialTheme.colorScheme.onErrorContainer,
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.padding(16.dp),
        )
      }
    }
  }
}

@Composable
private fun HomeOverviewChip(
  label: String,
  value: String,
  valueColor: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(BagiRataColors.SurfaceElevated)
        .padding(horizontal = 10.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = BagiRataColors.TextMuted)
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.ExtraBold,
      color = valueColor,
      maxLines = 1,
    )
  }
}

private fun createTempReceiptUri(context: Context): Uri {
  val imagesDir = File(context.cacheDir, "images").apply { mkdirs() }
  val imageFile = File.createTempFile("receipt_", ".jpg", imagesDir)
  return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
}
