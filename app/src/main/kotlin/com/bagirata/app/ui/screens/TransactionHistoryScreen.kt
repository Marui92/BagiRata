package com.bagirata.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.TransactionOverviewSummary
import com.bagirata.app.model.TransactionRecord
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TransactionHistoryScreen(
  uiState: BagiRataUiState,
  onOpenTransaction: (TransactionRecord) -> Unit,
  onDeleteTransaction: (String) -> Unit,
  onClearAllHistory: () -> Unit,
  onStartNewScan: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val overview = uiState.transactionOverview
  val history = uiState.transactionHistory
  var showClearAllDialog by remember { mutableStateOf(false) }
  var pendingDeleteRecord by remember { mutableStateOf<TransactionRecord?>(null) }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      TransactionOverviewDashboardCard(overview = overview)
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Riwayat Transaksi (${history.size})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = BagiRataColors.TextPrimary,
        )
        if (history.isNotEmpty()) {
          TextButton(onClick = { showClearAllDialog = true }) {
            Text("Hapus Semua", color = BagiRataColors.ErrorSoft, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }

    if (history.isEmpty()) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
          border = BorderStroke(1.dp, BagiRataColors.BorderSubtle),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(56.dp)
                  .clip(CircleShape)
                  .background(BagiRataColors.EmeraldDeep),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                Icons.Default.History,
                contentDescription = null,
                tint = BagiRataColors.EmeraldPrimary,
                modifier = Modifier.size(28.dp),
              )
            }
            Text(
              text = "Belum Ada Riwayat Transaksi",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = BagiRataColors.TextPrimary,
            )
            Text(
              text = "Setiap transaksi patungan yang sampai ke tahap Kirim WA akan otomatis tersimpan di sini beserta ringkasan nominalnya.",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.TextMuted,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
              onClick = onStartNewScan,
              shape = RoundedCornerShape(14.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = BagiRataColors.EmeraldPrimary,
                  contentColor = BagiRataColors.OnPrimary,
                ),
            ) {
              Text("Mulai Split Bill Sekarang", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    } else {
      items(history, key = { it.id }) { record ->
        TransactionHistoryCard(
          record = record,
          onClick = { onOpenTransaction(record) },
          onDelete = { pendingDeleteRecord = record },
        )
      }
    }
  }

  if (showClearAllDialog) {
    AlertDialog(
      onDismissRequest = { showClearAllDialog = false },
      containerColor = BagiRataColors.SurfaceCard,
      title = { Text("Hapus Semua Riwayat?", fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary) },
      text = {
        Text(
          text = "Seluruh ${history.size} riwayat transaksi yang tersimpan di perangkat ini akan dihapus permanen.",
          style = MaterialTheme.typography.bodyMedium,
          color = BagiRataColors.TextMuted,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showClearAllDialog = false
            onClearAllHistory()
          },
          colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.ErrorSoft, contentColor = Color.White),
        ) {
          Text("Hapus Semua")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearAllDialog = false }) { Text("Batal") }
      },
    )
  }

  pendingDeleteRecord?.let { rec ->
    AlertDialog(
      onDismissRequest = { pendingDeleteRecord = null },
      containerColor = BagiRataColors.SurfaceCard,
      title = { Text("Hapus Transaksi?", fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary) },
      text = {
        Text(
          text = "Hapus riwayat \"${rec.billTitle}\" (${Formatters.formatRupiah(rec.grandTotal)})?",
          style = MaterialTheme.typography.bodyMedium,
          color = BagiRataColors.TextMuted,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteTransaction(rec.id)
            pendingDeleteRecord = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.ErrorSoft, contentColor = Color.White),
        ) {
          Text("Hapus")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteRecord = null }) { Text("Batal") }
      },
    )
  }
}

@Composable
private fun TransactionOverviewDashboardCard(overview: TransactionOverviewSummary) {
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(
          Brush.linearGradient(
            colors = listOf(BagiRataColors.LogoNavy, Color(0xFF15304D))
          )
        )
        .padding(18.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Overview Transaksi",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF93C5FD),
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = Formatters.formatRupiah(overview.totalNominal),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          )
        }
        Box(
          modifier =
            Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(Color.White.copy(alpha = 0.12f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            Icons.Default.ReceiptLong,
            contentDescription = null,
            tint = Color(0xFF38BDF8),
            modifier = Modifier.size(24.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OverviewMetricPill(
          label = "Total Struk",
          value = "${overview.totalTransactions}",
          modifier = Modifier.weight(1f),
        )
        OverviewMetricPill(
          label = "Bulan Ini",
          value = "${overview.thisMonthTransactions} struk",
          subValue = Formatters.formatRupiah(overview.thisMonthNominal),
          modifier = Modifier.weight(1.3f),
        )
        OverviewMetricPill(
          label = "Rata-rata",
          value = Formatters.formatRupiah(overview.averagePerTransaction),
          modifier = Modifier.weight(1.3f),
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Status Pengiriman WA",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFCBD5E1),
          )
          Text(
            text = "${overview.totalSentRecipients}/${overview.totalBillRecipients} terkirim",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF34D399),
          )
        }
        LinearProgressIndicator(
          progress = { overview.sentProgressFraction },
          modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
          color = Color(0xFF10B981),
          trackColor = Color.White.copy(alpha = 0.15f),
        )
      }
    }
  }
}

@Composable
private fun OverviewMetricPill(
  label: String,
  value: String,
  subValue: String? = null,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(Color.White.copy(alpha = 0.1f))
        .padding(horizontal = 10.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
      color = Color.White,
      maxLines = 1,
    )
    if (subValue != null) {
      Text(
        text = subValue,
        style = MaterialTheme.typography.labelSmall,
        color = Color(0xFFFDBA74),
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun TransactionHistoryCard(
  record: TransactionRecord,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val dateStr = remember(record.createdAtEpochMs) { formatHistoryDate(record.createdAtEpochMs) }

  Card(
    colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
    border =
      BorderStroke(
        1.dp,
        if (record.isAllSent) BagiRataColors.SuccessGreen.copy(alpha = 0.35f) else BagiRataColors.BorderSubtle,
      ),
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = record.billTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BagiRataColors.TextPrimary,
          )
          Text(
            text = "$dateStr • ${record.items.size} item • ${record.people.size} orang",
            style = MaterialTheme.typography.bodySmall,
            color = BagiRataColors.TextMuted,
          )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
          Icon(
            Icons.Default.DeleteOutline,
            contentDescription = "Hapus Transaksi",
            tint = BagiRataColors.ErrorSoft,
            modifier = Modifier.size(20.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = Formatters.formatRupiah(record.grandTotal),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.ExtraBold,
          color = BagiRataColors.EmeraldPrimary,
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier =
              Modifier
                .clip(RoundedCornerShape(50))
                .background(if (record.isAllSent) BagiRataColors.SuccessBg else BagiRataColors.AmberBg)
                .border(
                  1.dp,
                  if (record.isAllSent) BagiRataColors.SuccessGreen.copy(alpha = 0.4f) else BagiRataColors.AmberWarn.copy(alpha = 0.4f),
                  RoundedCornerShape(50),
                )
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = if (record.isAllSent) Icons.Default.CheckCircle else Icons.Default.Schedule,
              contentDescription = null,
              tint = if (record.isAllSent) BagiRataColors.SuccessGreen else BagiRataColors.AmberWarn,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = if (record.isAllSent) "Semua Terkirim" else "${record.sentCount}/${record.people.size} Terkirim",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (record.isAllSent) BagiRataColors.SuccessGreen else BagiRataColors.AmberWarn,
            )
          }

          Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = "Buka Detail",
            tint = BagiRataColors.TextMuted,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

private fun formatHistoryDate(epochMs: Long): String {
  val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))
  return fmt.format(Date(epochMs))
}
