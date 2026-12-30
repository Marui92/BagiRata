package com.bagirata.app.ui.screens

import android.content.Intent
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bagirata.app.domain.TripSettlementCalculator
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.FriendCircle
import com.bagirata.app.model.Person
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import com.bagirata.app.whatsapp.WhatsAppSender

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripSettlementScreen(
  uiState: BagiRataUiState,
  onUpdateTripTitle: (String) -> Unit,
  onAddTripPerson: (name: String, phone: String) -> Unit,
  onApplyCircleToTrip: (FriendCircle) -> Unit,
  onRemoveTripPerson: (String) -> Unit,
  onAddTripExpense: (title: String, amount: Long, paidById: String, splitIds: Set<String>) -> Unit,
  onDeleteTripExpense: (String) -> Unit,
  onLoadDemoTrip: () -> Unit,
  onResetTrip: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val session = uiState.tripSession
  val summary = uiState.tripSummary

  var showAddPersonDialog by remember { mutableStateOf(false) }
  var showAddExpenseDialog by remember { mutableStateOf(false) }

  val contactLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val uri = result.data?.data ?: return@rememberLauncherForActivityResult
      val picked = WhatsAppSender.extractPickedContact(context, uri)
      if (picked != null) onAddTripPerson(picked.name, picked.phoneNumber)
    }

  val peopleById = remember(session.people) { session.people.associateBy { it.id } }

  Column(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Hero gradient summary card
      item {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(22.dp))
              .background(
                Brush.linearGradient(listOf(Color(0xFFF97316), Color(0xFFEA580C), Color(0xFFFB7185)))
              )
              .padding(18.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Total Pengeluaran Trip",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.88f),
                fontWeight = FontWeight.SemiBold,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (session.expenses.isEmpty()) {
                  TextButton(onClick = onLoadDemoTrip) {
                    Icon(Icons.Default.Science, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Contoh", color = Color.White, fontWeight = FontWeight.Bold)
                  }
                } else {
                  IconButton(onClick = onResetTrip, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset Trip", tint = Color.White, modifier = Modifier.size(18.dp))
                  }
                }
              }
            }
            Text(
              text = Formatters.formatRupiah(summary.totalExpenses),
              style = MaterialTheme.typography.headlineMedium,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
            )
            Text(
              text = "${session.people.size} peserta • ${session.expenses.size} pos talangan • ${summary.transfers.size} transfer settlement",
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.9f),
            )
          }
        }
      }

      item {
        OutlinedTextField(
          value = session.title,
          onValueChange = onUpdateTripTitle,
          label = { Text("Nama Trip / Acara") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      }

      // Participants card + Favorite circles quick-add
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
          elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = "Peserta Trip (${session.people.size})",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = BagiRataColors.TextPrimary,
            )

            if (uiState.friendCircles.isNotEmpty()) {
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                uiState.friendCircles.forEach { circle ->
                  AssistChip(
                    onClick = { onApplyCircleToTrip(circle) },
                    label = { Text("${circle.emoji} + ${circle.name} (${circle.members.size})", style = MaterialTheme.typography.labelSmall) },
                  )
                }
              }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = {
                  val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                  contactLauncher.launch(intent)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Kontak HP")
              }
              OutlinedButton(
                onClick = { showAddPersonDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Input Nama")
              }
            }

            if (session.people.isNotEmpty()) {
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                session.people.forEach { p ->
                  InputChip(
                    selected = true,
                    onClick = {},
                    leadingIcon = {
                      Box(
                        modifier = Modifier.size(20.dp).clip(CircleShape).background(BagiRataColors.avatarColorFor(p.name)),
                        contentAlignment = Alignment.Center,
                      ) {
                        Text(p.name.firstOrNull()?.uppercase() ?: "?", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                      }
                    },
                    label = { Text(p.name) },
                    trailingIcon = {
                      IconButton(onClick = { onRemoveTripPerson(p.id) }, modifier = Modifier.size(16.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Hapus", modifier = Modifier.size(13.dp))
                      }
                    },
                  )
                }
              }
            }
          }
        }
      }

      // Expenses section
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Pos Pengeluaran (${session.expenses.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BagiRataColors.TextPrimary,
            modifier = Modifier.weight(1f),
          )
          Button(
            onClick = { showAddExpenseDialog = true },
            enabled = session.people.isNotEmpty(),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Tambah Pos", fontWeight = FontWeight.Bold)
          }
        }
      }

      if (session.expenses.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Tambahkan peserta lalu catat siapa yang menalangi makan, kopi, bensin, atau parkir. BagiRata akan menghitung transfer paling ringkas secara otomatis.",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.TextMuted,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(session.expenses, key = { it.id }) { exp ->
          val payerName = peopleById[exp.paidByPersonId]?.name ?: "?"
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(exp.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary)
                Text(
                  text = "Ditalangi $payerName • dibagi ${exp.splitAmongPersonIds.size} orang",
                  style = MaterialTheme.typography.bodySmall,
                  color = BagiRataColors.TextMuted,
                )
              }
              Text(
                text = Formatters.formatRupiah(exp.amount),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = BagiRataColors.EmeraldPrimary,
              )
              IconButton(onClick = { onDeleteTripExpense(exp.id) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus", tint = BagiRataColors.ErrorSoft, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }

      // Settlement Instructions Section
      if (summary.transfers.isNotEmpty()) {
        item {
          Text(
            text = "Instruksi Transfer Settlement (${summary.transfers.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BagiRataColors.TextPrimary,
          )
        }

        items(summary.transfers) { transfer ->
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(transfer.fromPerson.name, fontWeight = FontWeight.Bold, color = BagiRataColors.ErrorSoft)
                  Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp), tint = BagiRataColors.TextMuted)
                  Text(transfer.toPerson.name, fontWeight = FontWeight.Bold, color = BagiRataColors.SuccessGreen)
                }
                Text(
                  text = Formatters.formatRupiah(transfer.amount),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.ExtraBold,
                  color = BagiRataColors.TextPrimary,
                )
              }
              if (transfer.fromPerson.hasWhatsAppNumber) {
                Button(
                  onClick = {
                    val msg = TripSettlementCalculator.buildSingleTransferMessage(session.title, transfer)
                    val ok = WhatsAppSender.openWhatsAppChat(context, transfer.fromPerson.phoneNumber, msg)
                    if (!ok) Toast.makeText(context, "WhatsApp tidak ditemukan", Toast.LENGTH_SHORT).show()
                  },
                  shape = RoundedCornerShape(12.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.SuccessGreen, contentColor = Color.White),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                  Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("WA", fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }
    }

    if (session.expenses.isNotEmpty()) {
      Button(
        onClick = {
          val text =
            TripSettlementCalculator.buildTripSummaryMessage(
              tripTitle = session.title,
              expenses = session.expenses,
              summary = summary,
              paymentProfile = uiState.paymentProfile,
            )
          WhatsAppSender.shareSummary(context, text)
        },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().padding(16.dp).height(54.dp),
      ) {
        Icon(Icons.Default.Share, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Bagikan Ringkasan Trip ke Grup", fontWeight = FontWeight.Bold)
      }
    }
  }

  if (showAddPersonDialog) {
    AddTripPersonDialog(
      onDismiss = { showAddPersonDialog = false },
      onAdd = { name, phone ->
        onAddTripPerson(name, phone)
        showAddPersonDialog = false
      },
    )
  }

  if (showAddExpenseDialog && session.people.isNotEmpty()) {
    AddTripExpenseDialog(
      people = session.people,
      onDismiss = { showAddExpenseDialog = false },
      onAdd = { title, amount, payerId, splitIds ->
        onAddTripExpense(title, amount, payerId, splitIds)
        showAddExpenseDialog = false
      },
    )
  }
}

@Composable
private fun AddTripPersonDialog(
  onDismiss: () -> Unit,
  onAdd: (name: String, phone: String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text("Tambah Peserta Trip", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("Nomor WA (opsional)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = { Button(onClick = { if (name.isNotBlank()) onAdd(name, phone) }) { Text("Tambah") } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTripExpenseDialog(
  people: List<Person>,
  onDismiss: () -> Unit,
  onAdd: (title: String, amount: Long, paidById: String, splitIds: Set<String>) -> Unit,
) {
  var title by remember { mutableStateOf("") }
  var amountText by remember { mutableStateOf("") }
  var payerId by remember { mutableStateOf(people.first().id) }
  var splitIds by remember { mutableStateOf(people.map { it.id }.toSet()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text("Tambah Pos Pengeluaran", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Keperluan (cth: Bensin & Tol)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
          label = { Text("Nominal (Rp)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text("Ditalangi oleh:", style = MaterialTheme.typography.labelMedium, color = BagiRataColors.TextMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          people.forEach { p ->
            FilterChip(selected = payerId == p.id, onClick = { payerId = p.id }, label = { Text(p.name) })
          }
        }
        Text("Dibagi rata untuk:", style = MaterialTheme.typography.labelMedium, color = BagiRataColors.TextMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          people.forEach { p ->
            val sel = p.id in splitIds
            FilterChip(
              selected = sel,
              onClick = { splitIds = if (sel) splitIds - p.id else splitIds + p.id },
              label = { Text(p.name) },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val amt = amountText.toLongOrNull() ?: 0L
          if (title.isNotBlank() && amt > 0L && splitIds.isNotEmpty()) {
            onAdd(title, amt, payerId, splitIds)
          }
        }
      ) { Text("Simpan") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
  )
}
