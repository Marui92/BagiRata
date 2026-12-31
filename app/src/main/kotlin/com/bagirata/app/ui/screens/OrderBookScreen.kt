package com.bagirata.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.bagirata.app.audio.OfflineSpeechHelper
import com.bagirata.app.audio.OrderAudioRecorder
import com.bagirata.app.data.AiConfig
import com.bagirata.app.model.BookedOrderItem
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.FriendCircle
import com.bagirata.app.model.Person
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import com.bagirata.app.whatsapp.WhatsAppSender
import java.io.File
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrderBookScreen(
  uiState: BagiRataUiState,
  aiConfig: AiConfig,
  onOpenSettings: () -> Unit,
  onUpdateBillTitle: (String) -> Unit,
  onAddPerson: (name: String, phone: String) -> Unit,
  onApplyCircle: (FriendCircle) -> Unit,
  onLinkPersonContact: (personId: String, name: String?, phone: String) -> Unit,
  onRemovePerson: (personId: String) -> Unit,
  onAudioRecorded: (File) -> Unit,
  onOfflineTranscript: (String) -> Unit,
  onAddBookedOrder: (name: String, qty: Int, personIds: Set<String>, isShared: Boolean) -> Unit,
  onUpdateBookedOrder: (id: String, name: String, qty: Int, personIds: Set<String>, isShared: Boolean) -> Unit,
  onDeleteBookedOrder: (id: String) -> Unit,
  onToggleBookedOrderPerson: (orderId: String, personId: String) -> Unit,
  onLoadDemoOrderBook: () -> Unit,
  onProceedToScanBill: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val audioRecorder = remember { OrderAudioRecorder() }
  val offlineSpeech = remember { OfflineSpeechHelper(context) }

  var isRecording by remember { mutableStateOf(false) }
  var recordingSeconds by remember { mutableIntStateOf(0) }
  var livePartialTranscript by remember { mutableStateOf("") }
  var localRecordingError by remember { mutableStateOf<String?>(null) }

  var showManualPersonDialog by remember { mutableStateOf(false) }
  var linkingPerson by remember { mutableStateOf<Person?>(null) }
  var showAddOrderDialog by remember { mutableStateOf(false) }
  var editingOrder by remember { mutableStateOf<BookedOrderItem?>(null) }
  var showTranscripts by remember { mutableStateOf(uiState.audioTranscripts.isNotEmpty()) }

  LaunchedEffect(uiState.audioTranscripts.size) {
    if (uiState.audioTranscripts.isNotEmpty()) {
      showTranscripts = true
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      audioRecorder.stopAndDiscard()
      offlineSpeech.stop()
    }
  }

  LaunchedEffect(isRecording) {
    if (isRecording) {
      recordingSeconds = 0
      while (isRecording) {
        delay(1000L)
        recordingSeconds++
      }
    }
  }

  fun beginRecording() {
    localRecordingError = null
    livePartialTranscript = ""
    if (aiConfig.isConfigured) {
      audioRecorder
        .start(context)
        .onSuccess { isRecording = true }
        .onFailure { err ->
          localRecordingError = "Gagal mulai merekam: ${err.localizedMessage ?: "cek izin mikrofon"}"
        }
    } else {
      isRecording = true
      offlineSpeech.startListening(
        onPartialText = { partial -> livePartialTranscript = partial },
        onFinalResult = { finalText ->
          isRecording = false
          livePartialTranscript = ""
          onOfflineTranscript(finalText)
        },
        onError = { errMsg ->
          isRecording = false
          livePartialTranscript = ""
          localRecordingError = errMsg
        },
      )
    }
  }

  fun stopRecording() {
    if (!isRecording) return
    isRecording = false
    if (aiConfig.isConfigured) {
      val file = audioRecorder.stop()
      if (file != null) {
        onAudioRecorded(file)
      } else {
        localRecordingError = "Rekaman terlalu pendek atau gagal disimpan. Coba rekam ulang."
      }
    } else {
      offlineSpeech.stopListening()
    }
  }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        beginRecording()
      } else {
        localRecordingError = "Izin mikrofon diperlukan untuk merekam pesanan audio."
      }
    }

  fun toggleRecording() {
    if (isRecording) {
      stopRecording()
      return
    }
    val hasMic =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    if (hasMic) {
      beginRecording()
    } else {
      micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  val addContactLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val uri = result.data?.data ?: return@rememberLauncherForActivityResult
      val picked = WhatsAppSender.extractPickedContact(context, uri)
      if (picked != null) {
        onAddPerson(picked.name, picked.phoneNumber)
      }
    }

  val linkContactLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val target = linkingPerson ?: return@rememberLauncherForActivityResult
      val uri = result.data?.data ?: return@rememberLauncherForActivityResult
      val picked = WhatsAppSender.extractPickedContact(context, uri)
      if (picked != null) {
        onLinkPersonContact(target.id, picked.name, picked.phoneNumber)
        linkingPerson = null
      }
    }

  Column(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        OutlinedTextField(
          value = uiState.billTitle,
          onValueChange = onUpdateBillTitle,
          label = { Text("Nama Acara / Restoran") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      }

      // Audio recording card (warm coral-tinted elevated studio card)
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
          elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .background(
                  Brush.linearGradient(
                    colors =
                      if (isRecording) {
                        listOf(BagiRataColors.ErrorBg, BagiRataColors.SurfaceCard)
                      } else {
                        listOf(BagiRataColors.SurfaceCard, BagiRataColors.BrandCoralSoft)
                      }
                  )
                )
                .padding(20.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              val isAiActive = aiConfig.isConfigured
              Row(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isAiActive) BagiRataColors.SuccessBg else BagiRataColors.AmberBg)
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  Icons.Default.AutoAwesome,
                  contentDescription = null,
                  modifier = Modifier.size(14.dp),
                  tint = if (isAiActive) BagiRataColors.SuccessGreen else BagiRataColors.AmberWarn,
                )
                Text(
                  text =
                    if (isAiActive) {
                      "${aiConfig.activeProviderLabel} Audio (Aktif)"
                    } else {
                      "Suara Offline • Tap set API Key"
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color = if (isAiActive) BagiRataColors.SuccessGreen else BagiRataColors.AmberWarn,
                  fontWeight = FontWeight.Bold,
                )
              }

              if (uiState.isProcessingAudio) {
                CircularProgressIndicator(color = BagiRataColors.BrandCoral)
                Text(
                  text = "AI sedang memetakan pesanan dari rekaman audio...",
                  style = MaterialTheme.typography.titleSmall,
                  color = BagiRataColors.TextPrimary,
                  textAlign = TextAlign.Center,
                )
              } else {
                Box(
                  modifier =
                    Modifier
                      .size(84.dp)
                      .clip(CircleShape)
                      .background(
                        if (isRecording) {
                          BagiRataColors.ErrorSoft.copy(alpha = 0.18f)
                        } else {
                          BagiRataColors.BrandCoral.copy(alpha = 0.15f)
                        }
                      ),
                  contentAlignment = Alignment.Center,
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(
                          if (isRecording) {
                            Brush.linearGradient(listOf(BagiRataColors.ErrorSoft, BagiRataColors.ErrorSoft))
                          } else {
                            Brush.linearGradient(listOf(BagiRataColors.BrandCoral, BagiRataColors.BrandCoralEnd))
                          }
                        )
                        .clickable(onClick = ::toggleRecording),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                      contentDescription = if (isRecording) "Hentikan Rekam" else "Mulai Rekam Pesanan",
                      tint = BagiRataColors.OnPrimary,
                      modifier = Modifier.size(32.dp),
                    )
                  }
                }

                if (isRecording) {
                  val mins = recordingSeconds / 60
                  val secs = recordingSeconds % 60
                  Text(
                    text = "Merekam... %02d:%02d — Ketuk untuk selesai".format(mins, secs),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BagiRataColors.ErrorSoft,
                  )
                  if (livePartialTranscript.isNotBlank()) {
                    Text(
                      text = "\"$livePartialTranscript\"",
                      style = MaterialTheme.typography.bodySmall,
                      color = BagiRataColors.TextMuted,
                      textAlign = TextAlign.Center,
                    )
                  }
                } else {
                  Text(
                    text =
                      if (uiState.bookedOrders.isEmpty()) {
                        "Rekam Pesanan Meja"
                      } else {
                        "Rekam Tambahan Pesanan"
                      },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BagiRataColors.TextPrimary,
                  )
                  Text(
                    text = "Contoh: \"Budi nasi goreng 1 sama es teh 2, Ani ayam bakar, pizza sharing buat Budi dan Ani\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = BagiRataColors.TextMuted,
                    textAlign = TextAlign.Center,
                  )
                }

                if (!isRecording && uiState.bookedOrders.isEmpty()) {
                  TextButton(onClick = onLoadDemoOrderBook) {
                    Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(16.dp), tint = BagiRataColors.EmeraldPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Muat Contoh Hasil Audio", color = BagiRataColors.EmeraldPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                  }
                }
              }
            }
          }
        }
      }

      val errText = localRecordingError ?: uiState.audioError
      if (errText != null) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.ErrorBg),
            border = BorderStroke(1.dp, BagiRataColors.ErrorSoft.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = errText,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
      }

      // Registered participants / contacts card
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceElevated),
          border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.3f)),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Peserta & Kontak WA (${uiState.people.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = BagiRataColors.TextPrimary,
              )
              if (uiState.peopleMissingWhatsAppCount > 0) {
                Text(
                  text = "${uiState.peopleMissingWhatsAppCount} belum link WA",
                  style = MaterialTheme.typography.labelSmall,
                  color = BagiRataColors.AmberWarn,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }

            if (uiState.friendCircles.isNotEmpty()) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                uiState.friendCircles.forEach { circle ->
                  AssistChip(
                    onClick = { onApplyCircle(circle) },
                    label = { Text("${circle.emoji} + ${circle.name} (${circle.members.size})", style = MaterialTheme.typography.labelSmall) },
                  )
                }
              }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = {
                  val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                  addContactLauncher.launch(intent)
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.5f)),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pilih Kontak")
              }

              OutlinedButton(
                onClick = { showManualPersonDialog = true },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BagiRataColors.CyanAccent.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BagiRataColors.CyanAccent),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Input Nama/WA")
              }
            }

            if (uiState.people.isEmpty()) {
              Text(
                text = "Tips: Pilih kontak teman dulu sebelum rekam agar AI mengenali nama mereka secara akurat.",
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.TextMuted,
              )
            } else {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                uiState.people.forEach { person ->
                  val missingWa = !person.hasWhatsAppNumber
                  InputChip(
                    selected = true,
                    onClick = { linkingPerson = person },
                    colors =
                      InputChipDefaults.inputChipColors(
                        selectedContainerColor =
                          if (missingWa) BagiRataColors.AmberBg else BagiRataColors.EmeraldPrimary.copy(alpha = 0.14f),
                        selectedLabelColor = if (missingWa) BagiRataColors.AmberWarn else BagiRataColors.TextPrimary,
                      ),
                    border =
                      InputChipDefaults.inputChipBorder(
                        enabled = true,
                        selected = true,
                        selectedBorderColor =
                          if (missingWa) BagiRataColors.AmberWarn.copy(alpha = 0.6f) else BagiRataColors.EmeraldPrimary.copy(alpha = 0.4f),
                      ),
                    leadingIcon = {
                      Box(
                        modifier =
                          Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(if (missingWa) BagiRataColors.AmberWarn else BagiRataColors.EmeraldPrimary),
                        contentAlignment = Alignment.Center,
                      ) {
                        Text(
                          text = person.name.firstOrNull()?.uppercase() ?: "?",
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = FontWeight.Bold,
                          color = BagiRataColors.OnPrimary,
                        )
                      }
                    },
                    label = {
                      Text(
                        if (missingWa) "${person.name} • Tap set WA" else person.name,
                        fontWeight = if (missingWa) FontWeight.SemiBold else FontWeight.Medium,
                      )
                    },
                    trailingIcon = {
                      IconButton(onClick = { onRemovePerson(person.id) }, modifier = Modifier.size(18.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Hapus", modifier = Modifier.size(14.dp))
                      }
                    },
                  )
                }
              }
            }
          }
        }
      }

      if (uiState.audioTranscripts.isNotEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
            border = BorderStroke(1.dp, BagiRataColors.BorderSubtle),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().clickable { showTranscripts = !showTranscripts },
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Ringkasan Transkrip Audio (${uiState.audioTranscripts.size})",
                  style = MaterialTheme.typography.labelLarge,
                  color = BagiRataColors.CyanAccent,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = if (showTranscripts) "Tutup" else "Lihat",
                  style = MaterialTheme.typography.labelSmall,
                  color = BagiRataColors.TextMuted,
                )
              }
              if (showTranscripts) {
                uiState.audioTranscripts.forEachIndexed { index, note ->
                  Text(
                    text = "${index + 1}. \"$note\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = BagiRataColors.TextMuted,
                  )
                }
              }
            }
          }
        }
      }

      // Booked orders header
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Order Book (${uiState.bookedOrders.size} pesanan)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BagiRataColors.TextPrimary,
          )
          OutlinedButton(
            onClick = { showAddOrderDialog = true },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.5f)),
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Tambah")
          }
        }
      }

      if (uiState.bookedOrders.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
            border = BorderStroke(1.dp, BagiRataColors.BorderSubtle),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Belum ada pesanan tercatat. Rekam audio saat memesan atau ketuk 'Tambah' untuk mencatat manual. Sesi tersimpan otomatis hingga bill keluar.",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.TextMuted,
              modifier = Modifier.padding(18.dp),
            )
          }
        }
      } else {
        items(uiState.bookedOrders, key = { it.id }) { order ->
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
            border =
              BorderStroke(
                1.dp,
                if (order.personIds.isNotEmpty()) BagiRataColors.EmeraldPrimary.copy(alpha = 0.35f) else BagiRataColors.BorderSubtle,
              ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(8.dp))
                      .background(BagiRataColors.EmeraldPrimary.copy(alpha = 0.14f))
                      .border(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                      .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                  Text(
                    text = "${order.quantity}x",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = BagiRataColors.EmeraldPrimary,
                  )
                }

                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = order.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = BagiRataColors.TextPrimary,
                  )
                  if (order.isShared && order.personIds.size > 1) {
                    Text(
                      text = "Patungan ${order.personIds.size} orang",
                      style = MaterialTheme.typography.labelSmall,
                      color = BagiRataColors.CyanAccent,
                    )
                  }
                }

                IconButton(onClick = { editingOrder = order }, modifier = Modifier.size(34.dp)) {
                  Icon(Icons.Default.Edit, contentDescription = "Edit", tint = BagiRataColors.TextMuted, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { onDeleteBookedOrder(order.id) }, modifier = Modifier.size(34.dp)) {
                  Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus", tint = BagiRataColors.ErrorSoft, modifier = Modifier.size(19.dp))
                }
              }

              if (uiState.people.isNotEmpty()) {
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  uiState.people.forEach { person ->
                    val selected = person.id in order.personIds
                    FilterChip(
                      selected = selected,
                      onClick = { onToggleBookedOrderPerson(order.id, person.id) },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = BagiRataColors.EmeraldPrimary.copy(alpha = 0.2f),
                          selectedLabelColor = BagiRataColors.EmeraldPrimary,
                          selectedLeadingIconColor = BagiRataColors.EmeraldPrimary,
                        ),
                      label = { Text(person.name, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                      leadingIcon =
                        if (selected) {
                          { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                        } else {
                          null
                        },
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    Button(
      onClick = onProceedToScanBill,
      enabled = !isRecording && !uiState.isProcessingAudio,
      shape = RoundedCornerShape(16.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = BagiRataColors.EmeraldPrimary,
          contentColor = BagiRataColors.OnPrimary,
        ),
      modifier = Modifier.fillMaxWidth().padding(16.dp).height(54.dp),
    ) {
      Text("Bill Sudah Keluar • Lanjut Scan Struk", fontWeight = FontWeight.Bold)
      Spacer(modifier = Modifier.width(8.dp))
      Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
    }
  }

  if (showManualPersonDialog) {
    AddOrderBookPersonDialog(
      onDismiss = { showManualPersonDialog = false },
      onAdd = { name, phone ->
        onAddPerson(name, phone)
        showManualPersonDialog = false
      },
    )
  }

  linkingPerson?.let { person ->
    LinkWhatsAppDialog(
      person = person,
      onPickContact = {
        val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
        linkContactLauncher.launch(intent)
      },
      onSaveDetails = { editedName, phone ->
        onLinkPersonContact(person.id, editedName, phone)
        linkingPerson = null
      },
      onDismiss = { linkingPerson = null },
    )
  }

  if (showAddOrderDialog) {
    BookedOrderEditDialog(
      title = "Tambah Pesanan ke Order Book",
      initialName = "",
      initialQty = 1,
      initialPersonIds = emptySet(),
      people = uiState.people,
      onDismiss = { showAddOrderDialog = false },
      onSave = { name, qty, pIds ->
        onAddBookedOrder(name, qty, pIds, pIds.size > 1)
        showAddOrderDialog = false
      },
    )
  }

  editingOrder?.let { order ->
    BookedOrderEditDialog(
      title = "Edit Pesanan",
      initialName = order.name,
      initialQty = order.quantity,
      initialPersonIds = order.personIds,
      people = uiState.people,
      onDismiss = { editingOrder = null },
      onSave = { name, qty, pIds ->
        onUpdateBookedOrder(order.id, name, qty, pIds, pIds.size > 1)
        editingOrder = null
      },
    )
  }
}

@Composable
private fun AddOrderBookPersonDialog(
  onDismiss: () -> Unit,
  onAdd: (name: String, phone: String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text("Tambah Peserta", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nama Teman") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("Nomor WA (opsional, bisa diisi nanti)") },
          placeholder = { Text("08123456789") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.isNotBlank()) onAdd(name, phone)
        }
      ) {
        Text("Tambah")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Batal") }
    },
  )
}

@Composable
fun LinkWhatsAppDialog(
  person: Person,
  onPickContact: () -> Unit,
  onSaveDetails: (newName: String, phone: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember(person.id) { mutableStateOf(person.name) }
  var phone by remember(person.id) { mutableStateOf(person.phoneNumber) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text("Edit Peserta / Hubungkan WA", fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Perbaiki nama jika perlu, pilih dari kontak HP, atau ketik nomor WhatsApp:",
          style = MaterialTheme.typography.bodySmall,
          color = BagiRataColors.TextMuted,
        )
        OutlinedButton(
          onClick = onPickContact,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Pilih dari Kontak HP")
        }
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nama Peserta") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("Nomor WA (opsional)") },
          placeholder = { Text("08123456789") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.isNotBlank() || Formatters.normalizeWhatsAppNumber(phone).isNotBlank()) {
            onSaveDetails(name.trim(), phone.trim())
          }
        }
      ) {
        Text("Simpan")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Batal") }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookedOrderEditDialog(
  title: String,
  initialName: String,
  initialQty: Int,
  initialPersonIds: Set<String>,
  people: List<Person>,
  onDismiss: () -> Unit,
  onSave: (name: String, qty: Int, personIds: Set<String>) -> Unit,
) {
  var name by remember { mutableStateOf(initialName) }
  var qtyText by remember { mutableStateOf(initialQty.toString()) }
  var selectedIds by remember { mutableStateOf(initialPersonIds) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text(title, fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nama Menu") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = qtyText,
          onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
          label = { Text("Jumlah (Qty)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (people.isNotEmpty()) {
          Text("Pemesan:", style = MaterialTheme.typography.labelMedium, color = BagiRataColors.TextMuted)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            people.forEach { p ->
              val isSel = p.id in selectedIds
              FilterChip(
                selected = isSel,
                onClick = {
                  selectedIds = if (isSel) selectedIds - p.id else selectedIds + p.id
                },
                label = { Text(p.name) },
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val qty = qtyText.toIntOrNull()?.coerceAtLeast(1) ?: 1
          if (name.isNotBlank()) onSave(name, qty, selectedIds)
        }
      ) {
        Text("Simpan")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Batal") }
    },
  )
}
