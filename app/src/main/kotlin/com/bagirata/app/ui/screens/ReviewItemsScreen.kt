package com.bagirata.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bagirata.app.model.BillItem
import com.bagirata.app.model.Formatters
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors

@Composable
fun ReviewItemsScreen(
  uiState: BagiRataUiState,
  onUpdateBillTitle: (String) -> Unit,
  onAddItem: (name: String, qty: Int, totalPrice: Long) -> Unit,
  onUpdateItem: (id: String, name: String, qty: Int, totalPrice: Long) -> Unit,
  onDeleteItem: (String) -> Unit,
  onUpdateExtras: (tax: Long, service: Long, discount: Long) -> Unit,
  onNext: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAddDialog by remember { mutableStateOf(false) }
  var editingItem by remember { mutableStateOf<BillItem?>(null) }
  var showExtrasDialog by remember { mutableStateOf(false) }
  var showReceiptPreview by remember { mutableStateOf(false) }
  val context = LocalContext.current
  val previewBitmap =
    remember(uiState.scannedImageUri, showReceiptPreview) {
      if (showReceiptPreview && uiState.scannedImageUri != null) {
        runCatching {
          context.contentResolver.openInputStream(uiState.scannedImageUri)?.use {
            BitmapFactory.decodeStream(it)
          }
        }.getOrNull()
      } else {
        null
      }
    }

  Column(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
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

      if (uiState.scannedImageUri != null) {
        item {
          OutlinedButton(
            onClick = { showReceiptPreview = !showReceiptPreview },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BagiRataColors.CyanAccent.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp), tint = BagiRataColors.CyanAccent)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = if (showReceiptPreview) "Sembunyikan Foto Struk Asli" else "Lihat Foto Struk Asli (untuk Cek)",
              color = BagiRataColors.CyanAccent,
            )
          }
          if (showReceiptPreview && previewBitmap != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Image(
              bitmap = previewBitmap.asImageBitmap(),
              contentDescription = "Foto Struk Asli",
              contentScale = ContentScale.FillWidth,
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .border(1.dp, BagiRataColors.BorderSubtle, RoundedCornerShape(14.dp)),
            )
          }
        }
      }

      if (uiState.hasActiveOrderBook) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.EmeraldDeep.copy(alpha = 0.6f)),
            border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BagiRataColors.EmeraldPrimary, modifier = Modifier.size(18.dp))
              Text(
                text = "Order Book aktif (${uiState.bookedOrders.size} pesanan). Saat lanjut ke Mapping, item struk akan dicocokkan otomatis dengan rekaman audio.",
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.TextPrimary,
              )
            }
          }
        }
      }

      if (uiState.scanError != null) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceElevated),
            border = BorderStroke(1.dp, BagiRataColors.CyanAccent.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(12.dp),
          ) {
            Text(
              text = uiState.scanError,
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.CyanAccent,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Daftar Pesanan (${uiState.items.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BagiRataColors.TextPrimary,
          )
          OutlinedButton(
            onClick = { showAddDialog = true },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.5f)),
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Tambah Item")
          }
        }
      }

      if (uiState.items.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
            border = BorderStroke(1.dp, BagiRataColors.BorderSubtle),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Belum ada item. Ketuk 'Tambah Item' untuk memasukkan pesanan.",
              style = MaterialTheme.typography.bodyMedium,
              color = BagiRataColors.TextMuted,
              modifier = Modifier.padding(20.dp),
            )
          }
        }
      } else {
        items(uiState.items, key = { it.id }) { item ->
          Card(
            colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
            border = BorderStroke(1.dp, BagiRataColors.BorderSubtle),
            shape = RoundedCornerShape(16.dp),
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
                    .clip(RoundedCornerShape(10.dp))
                    .background(BagiRataColors.EmeraldPrimary.copy(alpha = 0.14f))
                    .border(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "${item.quantity}x",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.EmeraldPrimary,
                )
              }

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = item.name,
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = BagiRataColors.TextPrimary,
                )
                Text(
                  text = Formatters.formatRupiah(item.totalPrice),
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.EmeraldPrimary,
                )
              }

              IconButton(onClick = { editingItem = item }, modifier = Modifier.size(36.dp)) {
                Icon(
                  Icons.Default.Edit,
                  contentDescription = "Edit",
                  tint = BagiRataColors.TextMuted,
                  modifier = Modifier.size(18.dp),
                )
              }
              IconButton(onClick = { onDeleteItem(item.id) }, modifier = Modifier.size(36.dp)) {
                Icon(
                  Icons.Default.DeleteOutline,
                  contentDescription = "Hapus",
                  tint = BagiRataColors.ErrorSoft,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }

      item {
        Spacer(modifier = Modifier.height(4.dp))
        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceElevated),
          border = BorderStroke(1.dp, BagiRataColors.EmeraldPrimary.copy(alpha = 0.35f)),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                "Pajak, Service & Diskon",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = BagiRataColors.TextPrimary,
              )
              TextButton(onClick = { showExtrasDialog = true }) {
                Text("Ubah", color = BagiRataColors.CyanAccent, fontWeight = FontWeight.SemiBold)
              }
            }
            SummaryRow("Subtotal Item", Formatters.formatRupiah(uiState.itemsSubtotal))
            SummaryRow("Pajak / PB1", Formatters.formatRupiah(uiState.extras.taxAmount))
            SummaryRow("Service Charge", Formatters.formatRupiah(uiState.extras.serviceAmount))
            if (uiState.extras.discountAmount > 0L) {
              SummaryRow("Diskon", "-${Formatters.formatRupiah(uiState.extras.discountAmount)}")
            }
            HorizontalDivider(color = BagiRataColors.BorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(
                "Total Struk",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = BagiRataColors.TextPrimary,
              )
              Text(
                Formatters.formatRupiah(uiState.billGrandTotal),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = BagiRataColors.EmeraldPrimary,
              )
            }
          }
        }
      }
    }

    Button(
      onClick = onNext,
      enabled = uiState.items.isNotEmpty() && !uiState.isAutoMatching,
      shape = RoundedCornerShape(16.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = BagiRataColors.EmeraldPrimary,
          contentColor = BagiRataColors.Background,
        ),
      modifier = Modifier.fillMaxWidth().padding(16.dp).height(54.dp),
    ) {
      if (uiState.isAutoMatching) {
        CircularProgressIndicator(
          color = BagiRataColors.Background,
          strokeWidth = 2.dp,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text("Mencocokkan dengan Order Book...", fontWeight = FontWeight.Bold)
      } else {
        Text(
          if (uiState.hasActiveOrderBook) "Auto-Mapping & Cek Teman" else "Lanjut Mapping ke Teman",
          fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
      }
    }
  }

  if (showAddDialog) {
    ItemEditDialog(
      title = "Tambah Item",
      initialName = "",
      initialQty = 1,
      initialPrice = 0L,
      onDismiss = { showAddDialog = false },
      onSave = { name, qty, price ->
        onAddItem(name, qty, price)
        showAddDialog = false
      },
    )
  }

  editingItem?.let { item ->
    ItemEditDialog(
      title = "Edit Item",
      initialName = item.name,
      initialQty = item.quantity,
      initialPrice = item.totalPrice,
      onDismiss = { editingItem = null },
      onSave = { name, qty, price ->
        onUpdateItem(item.id, name, qty, price)
        editingItem = null
      },
    )
  }

  if (showExtrasDialog) {
    ExtrasEditDialog(
      initialTax = uiState.extras.taxAmount,
      initialService = uiState.extras.serviceAmount,
      initialDiscount = uiState.extras.discountAmount,
      onDismiss = { showExtrasDialog = false },
      onSave = { tax, service, discount ->
        onUpdateExtras(tax, service, discount)
        showExtrasDialog = false
      },
    )
  }
}

@Composable
private fun SummaryRow(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = BagiRataColors.TextMuted)
    Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = BagiRataColors.TextPrimary)
  }
}

@Composable
private fun ItemEditDialog(
  title: String,
  initialName: String,
  initialQty: Int,
  initialPrice: Long,
  onDismiss: () -> Unit,
  onSave: (name: String, qty: Int, totalPrice: Long) -> Unit,
) {
  var name by remember { mutableStateOf(initialName) }
  var qtyText by remember { mutableStateOf(initialQty.toString()) }
  var priceText by remember { mutableStateOf(if (initialPrice > 0L) initialPrice.toString() else "") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text(title, fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nama Menu / Item") },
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
        OutlinedTextField(
          value = priceText,
          onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
          label = { Text("Total Harga (Rp)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val qty = qtyText.toIntOrNull()?.coerceAtLeast(1) ?: 1
          val price = priceText.toLongOrNull() ?: 0L
          if (name.isNotBlank() && price > 0L) {
            onSave(name, qty, price)
          }
        }
      ) {
        Text("Simpan")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Batal")
      }
    },
  )
}

@Composable
private fun ExtrasEditDialog(
  initialTax: Long,
  initialService: Long,
  initialDiscount: Long,
  onDismiss: () -> Unit,
  onSave: (tax: Long, service: Long, discount: Long) -> Unit,
) {
  var taxText by remember { mutableStateOf(if (initialTax > 0L) initialTax.toString() else "0") }
  var serviceText by remember { mutableStateOf(if (initialService > 0L) initialService.toString() else "0") }
  var discountText by remember { mutableStateOf(if (initialDiscount > 0L) initialDiscount.toString() else "0") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BagiRataColors.SurfaceCard,
    title = { Text("Pajak, Service & Diskon", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = taxText,
          onValueChange = { taxText = it.filter { ch -> ch.isDigit() } },
          label = { Text("Pajak / PB1 (Rp)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = serviceText,
          onValueChange = { serviceText = it.filter { ch -> ch.isDigit() } },
          label = { Text("Service Charge (Rp)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = discountText,
          onValueChange = { discountText = it.filter { ch -> ch.isDigit() } },
          label = { Text("Diskon (Rp)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            taxText.toLongOrNull() ?: 0L,
            serviceText.toLongOrNull() ?: 0L,
            discountText.toLongOrNull() ?: 0L,
          )
        }
      ) {
        Text("Terapkan")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Batal")
      }
    },
  )
}
