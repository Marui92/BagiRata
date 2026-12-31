package com.bagirata.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import android.widget.Toast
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bagirata.app.domain.BillCalculator
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.Person
import com.bagirata.app.model.PersonBillSummary
import com.bagirata.app.model.WhatsAppNarrativeMode
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import com.bagirata.app.whatsapp.ReceiptCardRenderer
import com.bagirata.app.whatsapp.WhatsAppSender
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SendWhatsAppScreen(
  uiState: BagiRataUiState,
  onMarkSent: (personId: String) -> Unit,
  onTogglePaid: (personId: String) -> Unit,
  onLinkPersonContact: (personId: String, name: String?, phone: String) -> Unit,
  onEnsureNarratives: (forceRegenerate: Boolean) -> Unit,
  onSelectNarrativeMode: (WhatsAppNarrativeMode) -> Unit,
  onCreateSharedBill: () -> Unit,
  onFinishTransaction: (openHistory: Boolean) -> Unit,
  onResetAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val summaries = uiState.summaries
  val allPaid = summaries.isNotEmpty() && uiState.paidCount == summaries.size
  var linkingPerson by remember { mutableStateOf<Person?>(null) }
  var pendingResendTarget by remember { mutableStateOf<Pair<PersonBillSummary, String>?>(null) }
  var showFinishDialog by remember { mutableStateOf(false) }

  LaunchedEffect(summaries.size, uiState.narrativeMode) {
    if (uiState.narrativeMode != WhatsAppNarrativeMode.OFF && summaries.isNotEmpty()) {
      onEnsureNarratives(false)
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

  fun launchWhatsAppForPerson(summary: PersonBillSummary, message: String, markAsSent: Boolean = true) {
    val launched =
      WhatsAppSender.openWhatsAppChat(
        context = context,
        phoneNumber = summary.person.phoneNumber,
        message = message,
        imageUri = uiState.scannedImageUri,
      )
    if (launched) {
      if (markAsSent) onMarkSent(summary.person.id)
    } else {
      Toast.makeText(context, "WhatsApp tidak ditemukan di perangkat", Toast.LENGTH_SHORT).show()
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header Summary Card with Sent & Paid Progress
      item {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(24.dp))
              .background(
                Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF0284C7), Color(0xFF0369A1)))
              )
              .padding(20.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = uiState.billTitle.ifBlank { "Ringkasan Tagihan" },
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
            )
            Text(
              text = "Total Struk: ${Formatters.formatRupiah(uiState.billGrandTotal)}  •  ${summaries.size} Orang",
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.92f),
              fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.22f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Text(
                  text = "Terkirim ${uiState.sentCount}/${summaries.size}",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                )
              }
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (allPaid) BagiRataColors.SuccessGreen else BagiRataColors.BrandCoral)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Text(
                  text =
                    if (allPaid) "Semua Lunas ✓"
                    else "Lunas ${uiState.paidCount}/${summaries.size} • Sisa ${Formatters.formatRupiah(uiState.currentUnpaidAmount)}",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                )
              }
            }
            if (uiState.paymentProfile.includeInWhatsApp && uiState.paymentProfile.activeAccounts.isNotEmpty()) {
              Text(
                text = "💳 Info rekening otomatis disertakan (${uiState.paymentProfile.activeAccounts.size} rekening aktif)",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFBAE6FD),
              )
            }
          }
        }
      }

      // Celebratory completion banner when all participants are marked Lunas
      if (allPaid) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.SuccessBg),
            border = BorderStroke(1.5.dp, BagiRataColors.SuccessGreen.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.CheckCircle,
                  contentDescription = null,
                  tint = BagiRataColors.SuccessGreen,
                  modifier = Modifier.size(28.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Semua Peserta Sudah Lunas! 🎉",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF14532D),
                  )
                  Text(
                    text = "Total ${Formatters.formatRupiah(uiState.billGrandTotal)} sudah beres & tersimpan di Riwayat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF166534),
                  )
                }
              }
              Button(
                onClick = { showFinishDialog = true },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.SuccessGreen, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(46.dp),
              ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Selesaikan & Tutup Transaksi", fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }

      // Interactive Web Bill Share Link card
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
          elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.Link, contentDescription = null, tint = BagiRataColors.EmeraldPrimary, modifier = Modifier.size(18.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Link Web Tagihan Interaktif",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.TextPrimary,
                )
                Text(
                  text = "Teman bisa buka rincian, salin rekening/QRIS & tandai lunas langsung di browser",
                  style = MaterialTheme.typography.labelSmall,
                  color = BagiRataColors.TextMuted,
                )
              }
            }

            if (!uiState.sharedBillError.isNullOrBlank()) {
              Text(
                text = uiState.sharedBillError,
                style = MaterialTheme.typography.labelSmall,
                color = BagiRataColors.ErrorSoft,
              )
            }

            if (!uiState.sharedBillUrl.isNullOrBlank()) {
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BagiRataColors.EmeraldDeep.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = uiState.sharedBillUrl,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.EmeraldPrimary,
                  modifier = Modifier.weight(1f),
                )
                IconButton(
                  onClick = {
                    copyToClipboard(context, uiState.sharedBillUrl)
                    Toast.makeText(context, "Link tagihan disalin", Toast.LENGTH_SHORT).show()
                  },
                  modifier = Modifier.size(30.dp),
                ) {
                  Icon(Icons.Default.ContentCopy, contentDescription = "Salin Link", tint = BagiRataColors.EmeraldPrimary, modifier = Modifier.size(16.dp))
                }
                IconButton(
                  onClick = {
                    WhatsAppSender.shareSummary(
                      context,
                      "Cek rincian patungan ${uiState.billTitle} di sini:\n${uiState.sharedBillUrl}",
                    )
                  },
                  modifier = Modifier.size(30.dp),
                ) {
                  Icon(Icons.Default.Share, contentDescription = "Bagikan Link", tint = BagiRataColors.EmeraldPrimary, modifier = Modifier.size(16.dp))
                }
              }
            }

            Button(
              onClick = onCreateSharedBill,
              enabled = !uiState.isCreatingSharedBill,
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (uiState.isCreatingSharedBill) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Membuat Link Web...", fontWeight = FontWeight.Bold)
              } else {
                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (uiState.sharedBillUrl.isNullOrBlank()) "Buat Link Web Tagihan" else "Perbarui Link Web Tagihan",
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }

      // Personalized narrative mode selector (auto-active in RANDOM mode by default)
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
          elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BagiRataColors.CyanAccent, modifier = Modifier.size(16.dp))
                Text(
                  text = "Catatan Personal di Pesan WA",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.TextPrimary,
                )
              }

              if (uiState.narrativeMode != WhatsAppNarrativeMode.OFF) {
                if (uiState.isGeneratingNarratives) {
                  CircularProgressIndicator(color = BagiRataColors.CyanAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                  TextButton(
                    onClick = { onEnsureNarratives(true) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                  ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Acak Ulang", tint = BagiRataColors.CyanAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Acak Ulang", style = MaterialTheme.typography.labelMedium, color = BagiRataColors.CyanAccent)
                  }
                }
              }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              WhatsAppNarrativeMode.entries.forEach { mode ->
                val selected = uiState.narrativeMode == mode
                FilterChip(
                  selected = selected,
                  onClick = { onSelectNarrativeMode(mode) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = if (mode == WhatsAppNarrativeMode.OFF) BagiRataColors.ErrorBg else BagiRataColors.EmeraldDeep,
                      selectedLabelColor = if (mode == WhatsAppNarrativeMode.OFF) BagiRataColors.ErrorSoft else BagiRataColors.EmeraldPrimary,
                    ),
                  label = {
                    Text(
                      text = "${mode.emoji} ${mode.label}",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    )
                  },
                )
              }
            }
          }
        }
      }

      items(summaries, key = { it.person.id }) { summary ->
        val personNarrative =
          if (uiState.narrativeMode != WhatsAppNarrativeMode.OFF) uiState.personNarratives[summary.person.id]
          else null
        val baseMessage =
          BillCalculator.buildWhatsAppMessage(
            summary = summary,
            billTitle = uiState.billTitle,
            narrative = personNarrative?.text,
            paymentProfile = uiState.paymentProfile,
          )
        val message =
          if (!uiState.sharedBillUrl.isNullOrBlank()) {
            "$baseMessage\n\n🔗 Cek rincian & konfirmasi bayar:\n${uiState.sharedBillUrl}"
          } else {
            baseMessage
          }
        val sentTimeLabel = summary.person.sentAtEpochMs?.let(::formatTimeHm)

        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
          elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
          border =
            when {
              summary.person.isPaid -> BorderStroke(1.5.dp, BagiRataColors.SuccessGreen.copy(alpha = 0.6f))
              summary.person.isSent -> BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.35f))
              else -> null
            },
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              val avatarColor = BagiRataColors.avatarColorFor(summary.person.name)
              Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(avatarColor),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = summary.person.name.firstOrNull()?.uppercase() ?: "?",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                )
              }

              Column(modifier = Modifier.weight(1f)) {
                Text(summary.person.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary)
                Text(
                  text =
                    if (summary.person.hasWhatsAppNumber) {
                      Formatters.formatDisplayPhone(summary.person.phoneNumber) +
                        if (sentTimeLabel != null) " • Terkirim $sentTimeLabel" else ""
                    } else {
                      "Belum ada nomor WA (dari audio)"
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = if (summary.person.hasWhatsAppNumber) BagiRataColors.TextMuted else BagiRataColors.AmberWarn,
                )
              }

              // Interactive Lunas / Belum Lunas toggle pill
              Row(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (summary.person.isPaid) BagiRataColors.SuccessGreen else BagiRataColors.SurfaceElevated)
                    .clickable { onTogglePaid(summary.person.id) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = if (summary.person.isPaid) Icons.Default.CheckCircle else Icons.Default.Paid,
                  contentDescription = "Tandai Lunas",
                  tint = if (summary.person.isPaid) Color.White else BagiRataColors.TextMuted,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = if (summary.person.isPaid) "Lunas" else "Tandai Lunas",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = if (summary.person.isPaid) Color.White else BagiRataColors.TextPrimary,
                )
              }
            }

            HorizontalDivider(color = BagiRataColors.BorderSubtle)

            if (summary.items.isEmpty()) {
              Text("Belum ada item untuk orang ini.", style = MaterialTheme.typography.bodySmall, color = BagiRataColors.TextMuted)
            } else {
              summary.items.forEach { share ->
                val note = if (share.splitCount > 1) " (1/${share.splitCount})" else ""
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("${share.item.name}$note", style = MaterialTheme.typography.bodyMedium, color = BagiRataColors.TextPrimary, modifier = Modifier.weight(1f))
                  Text(Formatters.formatRupiah(share.shareAmount), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = BagiRataColors.TextPrimary)
                }
              }
            }

            if (summary.taxShare > 0L) DetailRow("Pajak/PB1", Formatters.formatRupiah(summary.taxShare))
            if (summary.serviceShare > 0L) DetailRow("Service", Formatters.formatRupiah(summary.serviceShare))
            if (summary.discountShare > 0L) DetailRow("Diskon", "-${Formatters.formatRupiah(summary.discountShare)}")

            HorizontalDivider(color = BagiRataColors.BorderSubtle)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("Total Tagihan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary)
              Text(Formatters.formatRupiah(summary.grandTotal), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = BagiRataColors.EmeraldPrimary)
            }

            if (uiState.narrativeMode != WhatsAppNarrativeMode.OFF) {
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BagiRataColors.SurfaceElevated)
                    .padding(12.dp),
              ) {
                if (personNarrative != null) {
                  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = "Catatan WA • ${personNarrative.styleLabel}",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = BagiRataColors.EmeraldPrimary,
                    )
                    Text(personNarrative.text, style = MaterialTheme.typography.bodySmall, color = BagiRataColors.TextPrimary)
                  }
                } else if (uiState.isGeneratingNarratives) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = BagiRataColors.EmeraldPrimary, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                    Text("Menyiapkan catatan personal...", style = MaterialTheme.typography.bodySmall, color = BagiRataColors.TextMuted)
                  }
                }
              }
            }

            // Action Buttons Row
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (!summary.person.hasWhatsAppNumber) {
                Button(
                  onClick = { linkingPerson = summary.person },
                  shape = RoundedCornerShape(12.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.AmberWarn, contentColor = Color.White),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Set Nomor WA", fontWeight = FontWeight.Bold)
                }
              } else if (summary.person.isSent) {
                // Locked Sent button + Polite Reminder button when not yet paid
                if (!summary.person.isPaid) {
                  OutlinedButton(
                    onClick = {
                      val reminderMsg =
                        BillCalculator.buildPaymentReminderMessage(
                          summary = summary,
                          billTitle = uiState.billTitle,
                          paymentProfile = uiState.paymentProfile,
                        )
                      launchWhatsAppForPerson(summary, reminderMsg, markAsSent = false)
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BagiRataColors.BrandCoral.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = BagiRataColors.BrandCoralSoft, contentColor = BagiRataColors.BrandCoral),
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ingatkan Bayar", fontWeight = FontWeight.Bold)
                  }
                } else {
                  OutlinedButton(
                    onClick = {},
                    enabled = false,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BagiRataColors.SuccessGreen.copy(alpha = 0.45f)),
                    colors =
                      ButtonDefaults.outlinedButtonColors(
                        disabledContainerColor = BagiRataColors.SuccessBg,
                        disabledContentColor = BagiRataColors.SuccessGreen,
                      ),
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sudah Terkirim & Lunas", fontWeight = FontWeight.Bold)
                  }
                }

                IconButton(onClick = { pendingResendTarget = summary to message }) {
                  Icon(Icons.Default.Replay, contentDescription = "Kirim Ulang (Konfirmasi)", tint = BagiRataColors.AmberWarn)
                }
              } else {
                Button(
                  onClick = { launchWhatsAppForPerson(summary, message) },
                  shape = RoundedCornerShape(12.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.SuccessGreen, contentColor = Color.White),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Kirim ke WhatsApp", fontWeight = FontWeight.Bold)
                }
              }

              IconButton(
                onClick = {
                  copyToClipboard(context, message)
                  Toast.makeText(context, "Pesan disalin", Toast.LENGTH_SHORT).show()
                }
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Salin Pesan", tint = BagiRataColors.EmeraldPrimary)
              }
            }
          }
        }
      }
    }

    // Bottom Actions: Clear Selesai CTA + Compact Share Actions
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Button(
        onClick = { showFinishDialog = true },
        shape = RoundedCornerShape(14.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = if (allPaid) BagiRataColors.SuccessGreen else BagiRataColors.EmeraldPrimary,
            contentColor = Color.White,
          ),
        modifier = Modifier.fillMaxWidth().height(52.dp),
      ) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (allPaid) "Selesai & Tutup Transaksi" else "Selesai & Simpan ke Riwayat",
          fontWeight = FontWeight.Bold,
        )
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = {
            val cardUri =
              ReceiptCardRenderer.renderSummaryCardUri(
                context = context,
                billTitle = uiState.billTitle,
                summaries = summaries,
                extras = uiState.extras,
                grandTotal = uiState.billGrandTotal,
                paymentProfile = uiState.paymentProfile,
              )
            val groupText = BillCalculator.buildGroupSummaryMessage(summaries, uiState.billTitle, uiState.paymentProfile)
            WhatsAppSender.shareSummary(context, groupText, cardUri ?: uiState.scannedImageUri)
          },
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.45f)),
          modifier = Modifier.weight(1f).height(46.dp),
        ) {
          Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Kartu Gambar", fontWeight = FontWeight.SemiBold, maxLines = 1)
        }

        OutlinedButton(
          onClick = {
            val groupText = BillCalculator.buildGroupSummaryMessage(summaries, uiState.billTitle, uiState.paymentProfile)
            WhatsAppSender.shareSummary(context, groupText, uiState.scannedImageUri)
          },
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, BagiRataColors.BorderSubtle),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = BagiRataColors.TextPrimary),
          modifier = Modifier.weight(1f).height(46.dp),
        ) {
          Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Share Teks", fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
      }
    }
  }

  if (showFinishDialog) {
    val accentColor = if (allPaid) BagiRataColors.SuccessGreen else BagiRataColors.EmeraldPrimary
    val accentBg = if (allPaid) BagiRataColors.SuccessBg else BagiRataColors.EmeraldDeep

    Dialog(
      onDismissRequest = { showFinishDialog = false },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Surface(
        shape = RoundedCornerShape(28.dp),
        color = BagiRataColors.SurfaceCard,
        shadowElevation = 14.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          // Top hero header with subtle gradient & close button
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(accentBg.copy(alpha = 0.72f), BagiRataColors.SurfaceCard)
                  )
                )
                .padding(top = 12.dp, start = 20.dp, end = 12.dp, bottom = 8.dp),
          ) {
            IconButton(
              onClick = { showFinishDialog = false },
              modifier = Modifier.align(Alignment.TopEnd).size(34.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Tutup",
                tint = BagiRataColors.TextMuted,
                modifier = Modifier.size(20.dp),
              )
            }

            Column(
              modifier = Modifier.fillMaxWidth().padding(top = 10.dp, end = 8.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(accentBg),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier = Modifier.size(48.dp).clip(CircleShape).background(accentColor),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                  )
                }
              }

              Text(
                text = if (allPaid) "Transaksi Selesai!" else "Simpan & Tutup Sesi?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = BagiRataColors.TextPrimary,
                textAlign = TextAlign.Center,
              )

              Surface(
                shape = RoundedCornerShape(50),
                color = accentBg.copy(alpha = 0.85f),
              ) {
                Text(
                  text = uiState.billTitle.ifBlank { "Split Bill BagiRata" },
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = accentColor,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                )
              }
            }
          }

          // Structured summary receipt card + sync info + full-width stacked actions
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = BagiRataColors.SurfaceElevated,
              border = BorderStroke(1.dp, BagiRataColors.BorderSubtle),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Total Tagihan",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BagiRataColors.TextMuted,
                  )
                  Text(
                    text = Formatters.formatRupiah(uiState.billGrandTotal),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = BagiRataColors.TextPrimary,
                  )
                }

                HorizontalDivider(color = BagiRataColors.BorderSubtle)

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Terkirim WhatsApp",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BagiRataColors.TextMuted,
                  )
                  Surface(
                    shape = RoundedCornerShape(50),
                    color = BagiRataColors.EmeraldDeep,
                  ) {
                    Text(
                      text = "${uiState.sentCount}/${summaries.size} orang",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = BagiRataColors.EmeraldPrimary,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                  }
                }

                HorizontalDivider(color = BagiRataColors.BorderSubtle)

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Status Lunas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BagiRataColors.TextMuted,
                  )
                  Surface(
                    shape = RoundedCornerShape(50),
                    color = if (allPaid) BagiRataColors.SuccessBg else BagiRataColors.AmberBg,
                  ) {
                    Text(
                      text =
                        if (allPaid) {
                          "${uiState.paidCount}/${summaries.size} Lunas ✓"
                        } else {
                          "${uiState.paidCount}/${summaries.size} orang"
                        },
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = if (allPaid) BagiRataColors.SuccessGreen else BagiRataColors.AmberWarn,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                  }
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
              verticalAlignment = Alignment.Top,
            ) {
              Icon(
                imageVector = Icons.Default.CloudDone,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.padding(top = 1.dp).size(16.dp),
              )
              Text(
                text =
                  if (allPaid) {
                    "Semua peserta sudah lunas! Transaksi otomatis tersimpan di Riwayat & disinkronkan ke Cloud."
                  } else {
                    "Transaksi tetap tersimpan di Riwayat. Anda bisa membukanya lagi kapan saja untuk menandai peserta yang sudah transfer."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.TextMuted,
              )
            }

            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = {
                  showFinishDialog = false
                  Toast.makeText(context, "Transaksi tersimpan di Riwayat ✓", Toast.LENGTH_SHORT).show()
                  onFinishTransaction(true)
                },
                shape = RoundedCornerShape(14.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.White,
                  ),
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Lihat Riwayat", fontWeight = FontWeight.Bold)
              }

              OutlinedButton(
                onClick = {
                  showFinishDialog = false
                  Toast.makeText(context, "Transaksi tersimpan di Riwayat ✓", Toast.LENGTH_SHORT).show()
                  onFinishTransaction(false)
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, BagiRataColors.BorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BagiRataColors.TextPrimary),
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Kembali ke Beranda", fontWeight = FontWeight.Bold)
              }

              TextButton(
                onClick = { showFinishDialog = false },
                modifier = Modifier.align(Alignment.CenterHorizontally),
              ) {
                Text(
                  text = "Batal",
                  color = BagiRataColors.TextMuted,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }
      }
    }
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

  pendingResendTarget?.let { (summary, message) ->
    val timeInfo = summary.person.sentAtEpochMs?.let { " pada ${formatTimeHm(it)}" }.orEmpty()
    AlertDialog(
      onDismissRequest = { pendingResendTarget = null },
      containerColor = BagiRataColors.SurfaceCard,
      title = { Text("Kirim Ulang ke ${summary.person.name}?", fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary) },
      text = {
        Text(
          text = "Tagihan untuk ${summary.person.name} sudah ditandai terkirim$timeInfo. Yakin ingin membuka WhatsApp dan mengirim ulang?",
          style = MaterialTheme.typography.bodyMedium,
          color = BagiRataColors.TextMuted,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            pendingResendTarget = null
            launchWhatsAppForPerson(summary, message)
          }
        ) { Text("Ya, Kirim Ulang") }
      },
      dismissButton = { TextButton(onClick = { pendingResendTarget = null }) { Text("Batal") } },
    )
  }
}

@Composable
private fun DetailRow(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = BagiRataColors.TextMuted)
    Text(value, style = MaterialTheme.typography.bodySmall, color = BagiRataColors.TextMuted)
  }
}

private fun formatTimeHm(epochMs: Long): String {
  val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
  return fmt.format(Date(epochMs))
}

private fun copyToClipboard(context: Context, text: String) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  clipboard.setPrimaryClip(ClipData.newPlainText("BagiRata", text))
}
