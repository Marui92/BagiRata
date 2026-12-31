package com.bagirata.app.ui.screens

import android.content.Intent
import android.provider.ContactsContract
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.FriendCircle
import com.bagirata.app.model.Person
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import com.bagirata.app.whatsapp.WhatsAppSender

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MappingScreen(
  uiState: BagiRataUiState,
  onAddPerson: (name: String, phone: String) -> Unit,
  onApplyCircle: (FriendCircle) -> Unit,
  onLinkPersonContact: (personId: String, name: String?, phone: String) -> Unit,
  onRemovePerson: (personId: String) -> Unit,
  onToggleAssignee: (itemId: String, personId: String) -> Unit,
  onSplitAllEqually: () -> Unit,
  onRerunAutoMapping: () -> Unit,
  onNext: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showManualPersonDialog by remember { mutableStateOf(false) }
  var linkingPerson by remember { mutableStateOf<Person?>(null) }

  val contactPickerLauncher =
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
      if (uiState.autoMatchNotice != null || uiState.hasActiveOrderBook) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.EmeraldDeep.copy(alpha = 0.65f)),
            border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              if (uiState.isAutoMatching) {
                CircularProgressIndicator(
                  color = BagiRataColors.EmeraldPrimary,
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(18.dp),
                )
              } else {
                Icon(
                  Icons.Default.AutoAwesome,
                  contentDescription = null,
                  tint = BagiRataColors.EmeraldPrimary,
                  modifier = Modifier.size(18.dp),
                )
              }
              Text(
                text = uiState.autoMatchNotice ?: "Order Book aktif (${uiState.bookedOrders.size} pesanan)",
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.TextPrimary,
                modifier = Modifier.weight(1f),
              )
              if (uiState.hasActiveOrderBook && !uiState.isAutoMatching) {
                IconButton(onClick = onRerunAutoMapping, modifier = Modifier.size(32.dp)) {
                  Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Auto-Map Ulang",
                    tint = BagiRataColors.CyanAccent,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
          elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Kontak WhatsApp Teman (${uiState.people.size})",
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

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                  contactPickerLauncher.launch(intent)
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
                Text("Input Nomor")
              }
            }

            if (uiState.people.isNotEmpty()) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                uiState.people.forEach { person ->
                  val missingWa = !person.hasWhatsAppNumber
                  InputChip(
                    selected = true,
                    onClick = {
                      if (missingWa) linkingPerson = person
                    },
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
                          if (missingWa) BagiRataColors.AmberWarn.copy(alpha = 0.65f) else BagiRataColors.EmeraldPrimary.copy(alpha = 0.4f),
                      ),
                    leadingIcon = {
                      Box(
                        modifier =
                          Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(if (missingWa) BagiRataColors.AmberWarn else BagiRataColors.avatarColorFor(person.name)),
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
                        if (missingWa) {
                          "${person.name} • Tap link WA"
                        } else {
                          "${person.name} (${Formatters.formatDisplayPhone(person.phoneNumber)})"
                        }
                      )
                    },
                    trailingIcon = {
                      IconButton(
                        onClick = { onRemovePerson(person.id) },
                        modifier = Modifier.size(18.dp),
                      ) {
                        Icon(Icons.Default.Close, contentDescription = "Hapus", modifier = Modifier.size(14.dp))
                      }
                    },
                  )
                }
              }

              TextButton(onClick = onSplitAllEqually) {
                Icon(
                  Icons.Default.GroupAdd,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                  tint = BagiRataColors.CyanAccent,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Bagi Rata Semua Item ke Semua Teman", color = BagiRataColors.CyanAccent)
              }
            } else {
              Text(
                text = "Tambahkan minimal 1 kontak WhatsApp untuk mulai mapping pesanan.",
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.TextMuted,
              )
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Mapping Pesanan",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BagiRataColors.TextPrimary,
          )
          if (uiState.unassignedCount > 0) {
            Text(
              text = "${uiState.unassignedCount} belum dipilih",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.ErrorSoft,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      items(uiState.items, key = { it.id }) { item ->
        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
          elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
          border =
            if (item.assignedPersonIds.isNotEmpty()) {
              BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.3f))
            } else {
              null
            },
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = "${item.quantity}x ${item.name}",
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = BagiRataColors.TextPrimary,
                )
                if (item.autoMappedFromAudio) {
                  Row(
                    modifier =
                      Modifier
                        .clip(RoundedCornerShape(50))
                        .background(BagiRataColors.EmeraldPrimary.copy(alpha = 0.14f))
                        .border(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.35f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(
                      Icons.Default.AutoAwesome,
                      contentDescription = null,
                      tint = BagiRataColors.EmeraldPrimary,
                      modifier = Modifier.size(11.dp),
                    )
                    Text(
                      text = "Auto-mapped dari audio",
                      style = MaterialTheme.typography.labelSmall,
                      color = BagiRataColors.EmeraldPrimary,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }
              }
              Text(
                text = Formatters.formatRupiah(item.totalPrice),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = BagiRataColors.EmeraldPrimary,
              )
            }

            if (item.assignedPersonIds.size > 1) {
              val perPerson = item.totalPrice / item.assignedPersonIds.size
              Text(
                text = "Patungan ${item.assignedPersonIds.size} orang (~${Formatters.formatRupiah(perPerson)}/orang)",
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.CyanAccent,
              )
            }

            if (uiState.people.isNotEmpty()) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                uiState.people.forEach { person ->
                  val selected = person.id in item.assignedPersonIds
                  FilterChip(
                    selected = selected,
                    onClick = { onToggleAssignee(item.id, person.id) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BagiRataColors.EmeraldPrimary.copy(alpha = 0.2f),
                        selectedLabelColor = BagiRataColors.EmeraldPrimary,
                        selectedLeadingIconColor = BagiRataColors.EmeraldPrimary,
                      ),
                    label = { Text(person.name, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                    leadingIcon =
                      if (selected) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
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

    Button(
      onClick = onNext,
      enabled = uiState.people.isNotEmpty() && uiState.items.any { it.assignedPersonIds.isNotEmpty() },
      shape = RoundedCornerShape(16.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = BagiRataColors.EmeraldPrimary,
          contentColor = BagiRataColors.OnPrimary,
        ),
      modifier = Modifier.fillMaxWidth().padding(16.dp).height(54.dp),
    ) {
      Text("Lihat Ringkasan & Kirim WA", fontWeight = FontWeight.Bold)
      Spacer(modifier = Modifier.width(8.dp))
      Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
    }
  }

  if (showManualPersonDialog) {
    AddPersonDialog(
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
}

@Composable
private fun AddPersonDialog(
  onDismiss: () -> Unit,
  onAdd: (name: String, phone: String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text("Tambah Kontak WhatsApp", fontWeight = FontWeight.Bold) },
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
          label = { Text("Nomor WhatsApp (cth: 08123456789)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.isNotBlank() && Formatters.normalizeWhatsAppNumber(phone).isNotBlank()) {
            onAdd(name, phone)
          }
        }
      ) {
        Text("Tambah")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Batal")
      }
    },
  )
}
