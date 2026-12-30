package com.bagirata.app.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import com.bagirata.app.model.MonthlySpendingPoint
import com.bagirata.app.model.TransactionOverviewSummary
import com.bagirata.app.model.TransactionRecord
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryFilter(val label: String) {
  ALL("Semua"),
  UNPAID("Belum Lunas"),
  PAID("Lunas"),
}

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
  var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
  var showClearAllDialog by remember { mutableStateOf(false) }
  var pendingDeleteRecord by remember { mutableStateOf<TransactionRecord?>(null) }

  val filteredHistory =
    remember(history, selectedFilter) {
      when (selectedFilter) {
        HistoryFilter.ALL -> history
        HistoryFilter.UNPAID -> history.filter { !it.isAllPaid }
        HistoryFilter.PAID -> history.filter { it.isAllPaid }
      }
    }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      TransactionOverviewDashboardCard(overview = overview)
    }

    if (overview.totalTransactions > 0) {
      item {
        MonthlySpendingChartCard(
          points = overview.monthlyTrend,
          topMerchant = overview.topMerchant,
          topFriend = overview.topFriend,
        )
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Daftar Transaksi (${filteredHistory.size})",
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

        if (history.isNotEmpty()) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HistoryFilter.entries.forEach { filter ->
              FilterChip(
                selected = selectedFilter == filter,
                onClick = { selectedFilter = filter },
                label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
              )
            }
          }
        }
      }
    }

    if (filteredHistory.isEmpty()) {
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
              Icon(Icons.Default.History, contentDescription = null, tint = BagiRataColors.EmeraldPrimary, modifier = Modifier.size(28.dp))
            }
            Text(
              text = if (history.isEmpty()) "Belum Ada Riwayat Transaksi" else "Tidak Ada Transaksi di Filter Ini",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = BagiRataColors.TextPrimary,
            )
            Text(
              text =
                if (history.isEmpty()) {
                  "Setiap split bill yang masuk ke tahap Kirim WA otomatis tersimpan di sini beserta statistik bulanan & pelacakan lunas."
                } else {
                  "Coba pilih filter 'Semua' untuk melihat seluruh riwayat transaksi."
                },
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.TextMuted,
            )
            if (history.isEmpty()) {
              Spacer(modifier = Modifier.height(4.dp))
              Button(
                onClick = onStartNewScan,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
              ) {
                Text("Mulai Split Bill Sekarang", fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    } else {
      items(filteredHistory, key = { it.id }) { record ->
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
        ) { Text("Hapus Semua") }
      },
      dismissButton = { TextButton(onClick = { showClearAllDialog = false }) { Text("Batal") } },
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
        ) { Text("Hapus") }
      },
      dismissButton = { TextButton(onClick = { pendingDeleteRecord = null }) { Text("Batal") } },
    )
  }
}

@Composable
private fun TransactionOverviewDashboardCard(overview: TransactionOverviewSummary) {
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .background(
          Brush.linearGradient(colors = listOf(Color(0xFF0EA5E9), Color(0xFF0284C7), Color(0xFF0369A1)))
        )
        .padding(20.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Total Patungan (${overview.totalTransactions} Struk)",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.88f),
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
          modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.2f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OverviewMetricPill(
          label = "Piutang Belum Lunas",
          value = Formatters.formatRupiah(overview.totalUnpaidNominal),
          subValue = "${overview.unpaidRecipients} orang",
          valueTint = if (overview.totalUnpaidNominal > 0L) Color(0xFFFDE047) else Color(0xFF86EFAC),
          modifier = Modifier.weight(1.2f),
        )
        OverviewMetricPill(
          label = "Bulan Ini",
          value = Formatters.formatRupiah(overview.thisMonthNominal),
          subValue = "${overview.thisMonthTransactions} struk",
          valueTint = Color.White,
          modifier = Modifier.weight(1f),
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(text = "Progress Pelunasan", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
          Text(
            text = "${overview.totalPaidRecipients}/${overview.totalBillRecipients} lunas • ${overview.totalSentRecipients} terkirim",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF86EFAC),
          )
        }
        LinearProgressIndicator(
          progress = { overview.paidProgressFraction },
          modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
          color = Color(0xFF4ADE80),
          trackColor = Color.White.copy(alpha = 0.2f),
        )
      }
    }
  }
}

@Composable
private fun MonthlySpendingChartCard(
  points: List<MonthlySpendingPoint>,
  topMerchant: String?,
  topFriend: String?,
) {
  val maxAmount = (points.maxOfOrNull { it.totalAmount } ?: 0L).coerceAtLeast(1L)

  Card(
    colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    shape = RoundedCornerShape(22.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.BarChart, contentDescription = null, tint = BagiRataColors.EmeraldPrimary, modifier = Modifier.size(20.dp))
        Text("Statistik 6 Bulan Terakhir", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary)
      }

      Row(
        modifier = Modifier.fillMaxWidth().height(110.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
      ) {
        points.forEach { pt ->
          val frac = if (pt.totalAmount > 0L) (pt.totalAmount.toFloat() / maxAmount.toFloat()).coerceIn(0.12f, 1f) else 0.06f
          Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
          ) {
            if (pt.totalAmount > 0L) {
              val compactK = if (pt.totalAmount >= 1_000_000L) "${pt.totalAmount / 1_000_000}jt" else "${pt.totalAmount / 1000}rb"
              Text(text = compactK, style = MaterialTheme.typography.labelSmall, color = BagiRataColors.TextMuted, maxLines = 1)
              Spacer(modifier = Modifier.height(3.dp))
            }
            Box(
              modifier =
                Modifier
                  .fillMaxWidth(0.65f)
                  .height((72 * frac).dp)
                  .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                  .background(
                    if (pt.totalAmount > 0L) {
                      Brush.verticalGradient(listOf(BagiRataColors.BrandBlueLight, BagiRataColors.EmeraldPrimary))
                    } else {
                      Brush.verticalGradient(listOf(BagiRataColors.SurfaceElevated, BagiRataColors.SurfaceElevated))
                    }
                  )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = pt.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = BagiRataColors.TextMuted)
          }
        }
      }

      if (topMerchant != null || topFriend != null) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (topMerchant != null) {
            InsightMiniCard(label = "Tempat Terfavorit", value = topMerchant, bg = BagiRataColors.EmeraldDeep, modifier = Modifier.weight(1f))
          }
          if (topFriend != null) {
            InsightMiniCard(label = "Bestie Patungan", value = topFriend, bg = BagiRataColors.BrandCoralSoft, modifier = Modifier.weight(1f))
          }
        }
      }
    }
  }
}

@Composable
private fun InsightMiniCard(label: String, value: String, bg: Color, modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.clip(RoundedCornerShape(12.dp)).background(bg).padding(horizontal = 10.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = BagiRataColors.TextMuted)
    Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary, maxLines = 1)
  }
}

@Composable
private fun OverviewMetricPill(
  label: String,
  value: String,
  subValue: String,
  valueTint: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
    Text(text = value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = valueTint, maxLines = 1)
    Text(text = subValue, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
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
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(record.billTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BagiRataColors.TextPrimary)
          Text(
            text = "$dateStr • ${record.items.size} item • ${record.people.size} orang",
            style = MaterialTheme.typography.bodySmall,
            color = BagiRataColors.TextMuted,
          )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Transaksi", tint = BagiRataColors.ErrorSoft, modifier = Modifier.size(20.dp))
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = Formatters.formatRupiah(record.grandTotal),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = BagiRataColors.EmeraldPrimary,
          )
          if (!record.isAllPaid && record.unpaidAmount > 0L) {
            Text(
              text = "Sisa belum lunas: ${Formatters.formatRupiah(record.unpaidAmount)}",
              style = MaterialTheme.typography.labelSmall,
              color = BagiRataColors.BrandCoral,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier =
              Modifier
                .clip(RoundedCornerShape(50))
                .background(if (record.isAllPaid) BagiRataColors.SuccessBg else BagiRataColors.AmberBg)
                .border(
                  1.dp,
                  if (record.isAllPaid) BagiRataColors.SuccessGreen.copy(alpha = 0.4f) else BagiRataColors.AmberWarn.copy(alpha = 0.4f),
                  RoundedCornerShape(50),
                )
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = if (record.isAllPaid) Icons.Default.CheckCircle else Icons.Default.Schedule,
              contentDescription = null,
              tint = if (record.isAllPaid) BagiRataColors.SuccessGreen else BagiRataColors.AmberWarn,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = if (record.isAllPaid) "Lunas" else "${record.paidCount}/${record.people.size} Lunas",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (record.isAllPaid) BagiRataColors.SuccessGreen else BagiRataColors.AmberWarn,
            )
          }

          Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Buka Detail", tint = BagiRataColors.TextMuted, modifier = Modifier.size(18.dp))
        }
      }
    }
  }
}

private fun formatHistoryDate(epochMs: Long): String {
  val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))
  return fmt.format(Date(epochMs))
}
