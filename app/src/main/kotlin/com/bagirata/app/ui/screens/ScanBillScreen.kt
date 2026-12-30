package com.bagirata.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import java.io.File

@Composable
fun ScanBillScreen(
  uiState: BagiRataUiState,
  hasGeminiKey: Boolean,
  onOpenSettings: () -> Unit,
  onOpenOrderBook: () -> Unit,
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
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Active Order Book banner (or persisted draft from earlier meal)
    if (uiState.hasActiveOrderBook) {
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.EmeraldDeep.copy(alpha = 0.65f)),
        border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.55f)),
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
            Text("Edit", color = BagiRataColors.CyanAccent, fontWeight = FontWeight.Bold)
          }
          IconButton(onClick = onDiscardOrderBook, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Order Book", tint = BagiRataColors.ErrorSoft)
          }
        }
      }
    } else if (uiState.savedDraftSession != null) {
      val draft = uiState.savedDraftSession
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceElevated),
        border = BorderStroke(1.dp, BagiRataColors.CyanAccent.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(Icons.Default.Mic, contentDescription = null, tint = BagiRataColors.CyanAccent)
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

    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(24.dp))
          .background(
            Brush.linearGradient(
              colors =
                listOf(
                  BagiRataColors.EmeraldPrimary.copy(alpha = 0.16f),
                  BagiRataColors.CyanAccent.copy(alpha = 0.08f),
                  BagiRataColors.SurfaceCard,
                )
            )
          )
          .border(
            1.dp,
            Brush.linearGradient(
              listOf(
                BagiRataColors.EmeraldPrimary.copy(alpha = 0.55f),
                BagiRataColors.CyanAccent.copy(alpha = 0.25f),
              )
            ),
            RoundedCornerShape(24.dp),
          )
          .padding(22.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier =
            Modifier
              .size(64.dp)
              .clip(CircleShape)
              .background(BagiRataColors.EmeraldPrimary.copy(alpha = 0.18f))
              .border(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.5f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Default.DocumentScanner,
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            tint = BagiRataColors.EmeraldPrimary,
          )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = "Smart Split Bill ke WhatsApp",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = BagiRataColors.TextPrimary,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Scan struk langsung atau rekam pesanan pakai audio saat pesan agar otomatis ter-mapping ke kontak WA teman.",
          style = MaterialTheme.typography.bodyMedium,
          color = BagiRataColors.TextMuted,
          textAlign = TextAlign.Center,
        )
      }
    }

    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(BagiRataColors.SurfaceElevated)
          .border(
            1.dp,
            if (hasGeminiKey) BagiRataColors.EmeraldPrimary.copy(alpha = 0.45f) else BagiRataColors.CyanAccent.copy(alpha = 0.35f),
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
        tint = if (hasGeminiKey) BagiRataColors.EmeraldPrimary else BagiRataColors.CyanAccent,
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
        fontWeight = FontWeight.Medium,
        color = if (hasGeminiKey) BagiRataColors.EmeraldPrimary else BagiRataColors.CyanAccent,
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
            contentColor = BagiRataColors.Background,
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
        border = BorderStroke(1.dp, BagiRataColors.CyanAccent.copy(alpha = 0.5f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = BagiRataColors.CyanAccent),
        modifier = Modifier.fillMaxWidth().height(52.dp),
      ) {
        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
        Spacer(modifier = Modifier.width(10.dp))
        Text("Pilih Foto Struk dari Galeri", fontWeight = FontWeight.SemiBold)
      }

      // Optional Pre-Bill Audio Order Book entry
      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceElevated),
        border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.4f)),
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
                .background(BagiRataColors.EmeraldPrimary.copy(alpha = 0.16f))
                .border(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.Mic, contentDescription = null, tint = BagiRataColors.EmeraldPrimary)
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
          colors = ButtonDefaults.outlinedButtonColors(contentColor = BagiRataColors.TextPrimary),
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
          colors = ButtonDefaults.outlinedButtonColors(contentColor = BagiRataColors.TextPrimary),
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

private fun createTempReceiptUri(context: Context): Uri {
  val imagesDir = File(context.cacheDir, "images").apply { mkdirs() }
  val imageFile = File.createTempFile("receipt_", ".jpg", imagesDir)
  return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
}
