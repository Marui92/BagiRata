package com.bagirata.app.ui.screens

import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.FriendCircle
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import com.bagirata.app.whatsapp.WhatsAppSender

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupsScreen(
  uiState: BagiRataUiState,
  onCreateCircle: (name: String, emoji: String) -> Unit,
  onDeleteCircle: (circleId: String) -> Unit,
  onAddMemberToCircle: (circleId: String, name: String, phone: String) -> Unit,
  onRemoveMemberFromCircle: (circleId: String, memberId: String) -> Unit,
  onOpenTripMode: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showCreateDialog by remember { mutableStateOf(false) }
  var pickingForCircleId by remember { mutableStateOf<String?>(null) }
  var manualMemberForCircleId by remember { mutableStateOf<String?>(null) }

  val contactLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val circleId = pickingForCircleId ?: return@rememberLauncherForActivityResult
      val uri = result.data?.data ?: return@rememberLauncherForActivityResult
      val picked = WhatsAppSender.extractPickedContact(context, uri)
      if (picked != null) {
        onAddMemberToCircle(circleId, picked.name, picked.phoneNumber)
      }
      pickingForCircleId = null
    }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Featured Trip / Multi-Talangan Card
    item {
      Surface(
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 6.dp,
        color = BagiRataColors.BrandCoral,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(onClick = onOpenTripMode),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(
                Brush.linearGradient(listOf(Color(0xFFF97316), Color(0xFFEA580C), Color(0xFFFB7185)))
              )
              .padding(18.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(48.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(Color.White.copy(alpha = 0.22f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Default.FlightTakeoff, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Mode Trip / Multi-Talangan",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
              )
              Text(
                text =
                  if (uiState.tripSession.expenses.isNotEmpty()) {
                    "${uiState.tripSession.title} • ${uiState.tripSession.expenses.size} pengeluaran"
                  } else {
                    "Banyak yang nalangin? Hitung transfer paling ringkas otomatis"
                  },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f),
              )
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White)
          }
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Circle & Grup Favorit (${uiState.friendCircles.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BagiRataColors.TextPrimary,
          )
          Text(
            text = "1 ketuk masukkan semua teman saat Book Audio atau Mapping",
            style = MaterialTheme.typography.bodySmall,
            color = BagiRataColors.TextMuted,
          )
        }
        Button(
          onClick = { showCreateDialog = true },
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Buat Grup", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
      }
    }

    if (uiState.friendCircles.isEmpty()) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
          elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier = Modifier.size(56.dp).clip(CircleShape).background(BagiRataColors.EmeraldDeep),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Default.Groups, contentDescription = null, tint = BagiRataColors.EmeraldPrimary, modifier = Modifier.size(28.dp))
            }
            Text(
              text = "Belum Ada Grup Teman",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = BagiRataColors.TextPrimary,
            )
            Text(
              text = "Buat grup seperti \"Anak Kantor\" atau \"Geng Nongkrong\" supaya tidak perlu pilih kontak satu-satu tiap makan bareng.",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.TextMuted,
            )
          }
        }
      }
    } else {
      items(uiState.friendCircles, key = { it.id }) { circle ->
        FriendCircleCard(
          circle = circle,
          onPickContact = {
            pickingForCircleId = circle.id
            val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
            contactLauncher.launch(intent)
          },
          onAddManual = { manualMemberForCircleId = circle.id },
          onRemoveMember = { memberId -> onRemoveMemberFromCircle(circle.id, memberId) },
          onDeleteCircle = { onDeleteCircle(circle.id) },
        )
      }
    }
  }

  if (showCreateDialog) {
    CreateCircleDialog(
      onDismiss = { showCreateDialog = false },
      onCreate = { name, emoji ->
        onCreateCircle(name, emoji)
        showCreateDialog = false
      },
    )
  }

  manualMemberForCircleId?.let { circleId ->
    AddCircleMemberDialog(
      onDismiss = { manualMemberForCircleId = null },
      onAdd = { name, phone ->
        onAddMemberToCircle(circleId, name, phone)
        manualMemberForCircleId = null
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FriendCircleCard(
  circle: FriendCircle,
  onPickContact: () -> Unit,
  onAddManual: () -> Unit,
  onRemoveMember: (String) -> Unit,
  onDeleteCircle: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(BagiRataColors.EmeraldDeep),
            contentAlignment = Alignment.Center,
          ) {
            Text(text = circle.emoji, style = MaterialTheme.typography.titleLarge)
          }
          Column {
            Text(
              text = circle.name,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = BagiRataColors.TextPrimary,
            )
            Text(
              text = "${circle.members.size} anggota",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.TextMuted,
            )
          }
        }
        IconButton(onClick = onDeleteCircle, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Grup", tint = BagiRataColors.ErrorSoft)
        }
      }

      if (circle.members.isNotEmpty()) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          circle.members.forEach { member ->
            InputChip(
              selected = true,
              onClick = {},
              colors =
                InputChipDefaults.inputChipColors(
                  selectedContainerColor = BagiRataColors.SurfaceElevated,
                  selectedLabelColor = BagiRataColors.TextPrimary,
                ),
              leadingIcon = {
                Box(
                  modifier = Modifier.size(20.dp).clip(CircleShape).background(BagiRataColors.avatarColorFor(member.name)),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = member.name.firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                  )
                }
              },
              label = { Text(member.name, style = MaterialTheme.typography.labelMedium) },
              trailingIcon = {
                IconButton(onClick = { onRemoveMember(member.id) }, modifier = Modifier.size(16.dp)) {
                  Icon(Icons.Default.Close, contentDescription = "Hapus", modifier = Modifier.size(13.dp))
                }
              },
            )
          }
        }
      } else {
        Text(
          text = "Belum ada anggota. Tambahkan kontak teman ke grup ini.",
          style = MaterialTheme.typography.bodySmall,
          color = BagiRataColors.TextMuted,
        )
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = onPickContact,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Dari Kontak", style = MaterialTheme.typography.labelLarge)
        }
        OutlinedButton(
          onClick = onAddManual,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Input Manual", style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateCircleDialog(
  onDismiss: () -> Unit,
  onCreate: (name: String, emoji: String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  val emojiOptions = listOf("🏢", "☕", "🎉", "🏠", "✈️", "🍜", "⚽")
  var selectedEmoji by remember { mutableStateOf(emojiOptions.first()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text("Buat Grup Favorit", fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nama Grup") },
          placeholder = { Text("Contoh: Anak Kantor") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text("Pilih Ikon:", style = MaterialTheme.typography.labelMedium, color = BagiRataColors.TextMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          emojiOptions.forEach { emoji ->
            FilterChip(
              selected = selectedEmoji == emoji,
              onClick = { selectedEmoji = emoji },
              label = { Text(emoji) },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = { if (name.isNotBlank()) onCreate(name, selectedEmoji) }) { Text("Simpan") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Batal") }
    },
  )
}

@Composable
private fun AddCircleMemberDialog(
  onDismiss: () -> Unit,
  onAdd: (name: String, phone: String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text("Tambah Anggota Grup", fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary) },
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
          label = { Text("Nomor WhatsApp") },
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
          if (name.isNotBlank() && Formatters.normalizeWhatsAppNumber(phone).isNotBlank()) {
            onAdd(name, phone)
          }
        }
      ) { Text("Tambah") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Batal") }
    },
  )
}
