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
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bagirata.app.domain.BillCalculator
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.Person
import com.bagirata.app.model.PersonBillSummary
import com.bagirata.app.model.WhatsAppNarrativeMode
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import com.bagirata.app.whatsapp.WhatsAppSender
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SendWhatsAppScreen(
  uiState: BagiRataUiState,
  onMarkSent: (personId: String) -> Unit,
  onLinkPersonContact: (personId: String, name: String?, phone: String) -> Unit,
  onEnsureNarratives: (forceRegenerate: Boolean) -> Unit,
  onSelectNarrativeMode: (WhatsAppNarrativeMode) -> Unit,
  onResetAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val summaries = uiState.summaries
  var linkingPerson by remember { mutableStateOf<Person?>(null) }
  var pendingResendTarget by remember { mutableStateOf<Pair<PersonBillSummary, String>?>(null) }

  // Auto-generate personalized narratives upon entering SendWhatsAppScreen (enabled by default in RANDOM mode)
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

  fun launchWhatsAppForPerson(summary: PersonBillSummary, message: String) {
    val launched =
      WhatsAppSender.openWhatsAppChat(
        context = context,
        phoneNumber = summary.person.phoneNumber,
        message = message,
        imageUri = uiState.scannedImageUri,
      )
    if (launched) {
      onMarkSent(summary.person.id)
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
      item {
        val allSent = summaries.isNotEmpty() && uiState.sentCount == summaries.size
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(
                Brush.linearGradient(
                  listOf(
                    BagiRataColors.EmeraldPrimary.copy(alpha = 0.2f),
                    BagiRataColors.SurfaceElevated,
                  )
                )
              )
              .border(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
              .padding(18.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = uiState.billTitle.ifBlank { "Ringkasan Tagihan" },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = BagiRataColors.TextPrimary,
                modifier = Modifier.weight(1f),
              )
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                      if (allSent) BagiRataColors.EmeraldPrimary else BagiRataColors.SurfaceCard
                    )
                    .border(
                      1.dp,
                      if (allSent) BagiRataColors.EmeraldPrimary else BagiRataColors.BorderSubtle,
                      RoundedCornerShape(50),
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Text(
                  text = "Terkirim ${uiState.sentCount}/${summaries.size}",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = if (allSent) BagiRataColors.Background else BagiRataColors.EmeraldPrimary,
                )
              }
            }
            Text(
              text = "Total Struk: ${Formatters.formatRupiah(uiState.billGrandTotal)}  •  ${summaries.size} Orang",
              style = MaterialTheme.typography.bodyMedium,
              color = BagiRataColors.EmeraldPrimary,
              fontWeight = FontWeight.SemiBold,
            )
            if (uiState.scannedImageUri != null) {
              Text(
                text = "Foto struk asli akan ikut dilampirkan saat kirim ke WhatsApp",
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.CyanAccent,
              )
            }
          }
        }
      }

      // Personalized narrative mode selector (auto-active in RANDOM mode by default)
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceElevated),
          border =
            BorderStroke(
              1.dp,
              if (uiState.narrativeMode != WhatsAppNarrativeMode.OFF) {
                BagiRataColors.CyanAccent.copy(alpha = 0.4f)
              } else {
                BagiRataColors.BorderSubtle
              },
            ),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  Icons.Default.AutoAwesome,
                  contentDescription = null,
                  tint = BagiRataColors.CyanAccent,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "Catatan Personal di Pesan WA",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.TextPrimary,
                )
              }

              if (uiState.narrativeMode != WhatsAppNarrativeMode.OFF) {
                if (uiState.isGeneratingNarratives) {
                  CircularProgressIndicator(
                    color = BagiRataColors.CyanAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                  )
                } else {
                  TextButton(
                    onClick = { onEnsureNarratives(true) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                  ) {
                    Icon(
                      Icons.Default.Refresh,
                      contentDescription = "Acak Ulang",
                      tint = BagiRataColors.CyanAccent,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Acak Ulang", style = MaterialTheme.typography.labelMedium, color = BagiRataColors.CyanAccent)
                  }
                }
              }
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              WhatsAppNarrativeMode.entries.forEach { mode ->
                val selected = uiState.narrativeMode == mode
                FilterChip(
                  selected = selected,
                  onClick = { onSelectNarrativeMode(mode) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor =
                        if (mode == WhatsAppNarrativeMode.OFF) {
                          BagiRataColors.ErrorBg
                        } else {
                          BagiRataColors.CyanAccent.copy(alpha = 0.2f)
                        },
                      selectedLabelColor =
                        if (mode == WhatsAppNarrativeMode.OFF) {
                          BagiRataColors.ErrorSoft
                        } else {
                          BagiRataColors.CyanAccent
                        },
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
          if (uiState.narrativeMode != WhatsAppNarrativeMode.OFF) {
            uiState.personNarratives[summary.person.id]
          } else {
            null
          }
        val message =
          BillCalculator.buildWhatsAppMessage(
            summary = summary,
            billTitle = uiState.billTitle,
            narrative = personNarrative?.text,
          )
        val sentTimeLabel = summary.person.sentAtEpochMs?.let(::formatTimeHm)

        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
          border =
            BorderStroke(
              1.dp,
              if (summary.person.isSent) BagiRataColors.EmeraldPrimary.copy(alpha = 0.55f) else BagiRataColors.BorderSubtle,
            ),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(BagiRataColors.EmeraldPrimary.copy(alpha = 0.16f))
                    .border(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = summary.person.name.firstOrNull()?.uppercase() ?: "?",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.EmeraldPrimary,
                )
              }

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = summary.person.name,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.TextPrimary,
                )
                Text(
                  text =
                    if (summary.person.hasWhatsAppNumber) {
                      Formatters.formatDisplayPhone(summary.person.phoneNumber)
                    } else {
                      "Belum ada nomor WA (dari audio)"
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = if (summary.person.hasWhatsAppNumber) BagiRataColors.TextMuted else BagiRataColors.AmberWarn,
                )
              }

              if (summary.person.isSent) {
                AssistChip(
                  onClick = {},
                  label = {
                    Text(
                      text = if (sentTimeLabel != null) "Terkirim $sentTimeLabel" else "Terkirim",
                      color = BagiRataColors.EmeraldPrimary,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                    )
                  },
                  leadingIcon = {
                    Icon(
                      Icons.Default.CheckCircle,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                      tint = BagiRataColors.EmeraldPrimary,
                    )
                  },
                )
              }
            }

            HorizontalDivider(color = BagiRataColors.BorderSubtle)

            if (summary.items.isEmpty()) {
              Text(
                text = "Belum ada item untuk orang ini.",
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.TextMuted,
              )
            } else {
              summary.items.forEach { share ->
                val note = if (share.splitCount > 1) " (1/${share.splitCount})" else ""
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(
                    text = "${share.item.name}$note",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BagiRataColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                  )
                  Text(
                    text = Formatters.formatRupiah(share.shareAmount),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = BagiRataColors.TextPrimary,
                  )
                }
              }
            }

            if (summary.taxShare > 0L) {
              DetailRow("Pajak/PB1", Formatters.formatRupiah(summary.taxShare))
            }
            if (summary.serviceShare > 0L) {
              DetailRow("Service", Formatters.formatRupiah(summary.serviceShare))
            }
            if (summary.discountShare > 0L) {
              DetailRow("Diskon", "-${Formatters.formatRupiah(summary.discountShare)}")
            }

            HorizontalDivider(color = BagiRataColors.BorderSubtle)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(
                "Total Tagihan",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = BagiRataColors.TextPrimary,
              )
              Text(
                text = Formatters.formatRupiah(summary.grandTotal),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = BagiRataColors.EmeraldPrimary,
              )
            }

            // Personalized narrative preview box
            if (uiState.narrativeMode != WhatsAppNarrativeMode.OFF) {
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BagiRataColors.SurfaceElevated)
                    .border(1.dp, BagiRataColors.CyanAccent.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
              ) {
                if (personNarrative != null) {
                  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = "Catatan WA • ${personNarrative.styleLabel}",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = BagiRataColors.CyanAccent,
                    )
                    Text(
                      text = personNarrative.text,
                      style = MaterialTheme.typography.bodySmall,
                      color = BagiRataColors.TextPrimary,
                    )
                  }
                } else if (uiState.isGeneratingNarratives) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    CircularProgressIndicator(
                      color = BagiRataColors.CyanAccent,
                      strokeWidth = 2.dp,
                      modifier = Modifier.size(14.dp),
                    )
                    Text(
                      text = "Menyiapkan catatan personal...",
                      style = MaterialTheme.typography.bodySmall,
                      color = BagiRataColors.TextMuted,
                    )
                  }
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (!summary.person.hasWhatsAppNumber) {
                Button(
                  onClick = { linkingPerson = summary.person },
                  shape = RoundedCornerShape(12.dp),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = BagiRataColors.AmberWarn,
                      contentColor = BagiRataColors.Background,
                    ),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Set Nomor WA", fontWeight = FontWeight.Bold)
                }
              } else if (summary.person.isSent) {
                // Locked button preventing accidental duplicate WhatsApp sends
                OutlinedButton(
                  onClick = {},
                  enabled = false,
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.45f)),
                  colors =
                    ButtonDefaults.outlinedButtonColors(
                      disabledContainerColor = BagiRataColors.EmeraldDeep.copy(alpha = 0.45f),
                      disabledContentColor = BagiRataColors.EmeraldPrimary,
                    ),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Sudah Terkirim", fontWeight = FontWeight.Bold)
                }

                // Explicit resend button behind a confirmation dialog
                IconButton(
                  onClick = { pendingResendTarget = summary to message }
                ) {
                  Icon(
                    Icons.Default.Replay,
                    contentDescription = "Kirim Ulang (Perlu Konfirmasi)",
                    tint = BagiRataColors.AmberWarn,
                  )
                }
              } else {
                Button(
                  onClick = { launchWhatsAppForPerson(summary, message) },
                  shape = RoundedCornerShape(12.dp),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = BagiRataColors.EmeraldPrimary,
                      contentColor = BagiRataColors.Background,
                    ),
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
                Icon(Icons.Default.ContentCopy, contentDescription = "Salin Pesan", tint = BagiRataColors.CyanAccent)
              }
            }
          }
        }
      }
    }

    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedButton(
        onClick = {
          val groupText = BillCalculator.buildGroupSummaryMessage(summaries, uiState.billTitle)
          WhatsAppSender.shareSummary(context, groupText, uiState.scannedImageUri)
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BagiRataColors.CyanAccent.copy(alpha = 0.5f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = BagiRataColors.CyanAccent),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Icon(Icons.Default.Share, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Bagikan Ringkasan ke Grup", fontWeight = FontWeight.SemiBold)
      }

      OutlinedButton(
        onClick = onResetAll,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BagiRataColors.BorderSubtle),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = BagiRataColors.TextPrimary),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Icon(Icons.Default.Refresh, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Scan Struk Baru")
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
      onSaveManualPhone = { phone ->
        onLinkPersonContact(person.id, null, phone)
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
      title = { Text("Kirim Ulang ke ${summary.person.name}?", fontWeight = FontWeight.Bold) },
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
        ) {
          Text("Ya, Kirim Ulang")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingResendTarget = null }) {
          Text("Batal")
        }
      },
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
