package com.bagirata.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bagirata.app.data.SubscriptionPlanItem
import com.bagirata.app.model.Formatters
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors

@Composable
fun UpgradeProScreen(
  uiState: BagiRataUiState,
  onDismiss: () -> Unit,
  onClaimTrial: () -> Unit,
  onRedeemVoucher: (String) -> Unit,
  onRequestUpgrade: (planCode: String) -> Unit,
  onCancelPro: () -> Unit,
  onOpenAdvancedByok: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val overview = uiState.subscriptionOverview
  val user = overview?.user ?: uiState.authSession.user
  val quota = overview?.quota ?: uiState.authSession.quota
  val isPro = user?.isPro == true

  val fallbackPlans =
    remember {
      listOf(
        SubscriptionPlanItem(
          code = "pro_monthly",
          name = "BagiRata Pro Bulanan",
          priceIdr = 29000L,
          durationDays = 30,
          dailyAiLimit = 300,
          badge = "Populer",
          features =
            listOf(
              "300 request AI / hari (10x lipat dari Free)",
              "Scan Struk AI, Rekam Audio & Auto-Mapping prioritas",
              "Cloud Sync lintas perangkat tanpa batas",
            ),
        ),
        SubscriptionPlanItem(
          code = "pro_yearly",
          name = "BagiRata Pro Tahunan",
          priceIdr = 249000L,
          durationDays = 365,
          dailyAiLimit = 500,
          badge = "Hemat 28%",
          features =
            listOf(
              "500 request AI / hari untuk grup & trip rutin",
              "Semua benefit Pro Bulanan + kuota ekstra",
              "Hemat Rp 99.000 dibanding bayar bulanan",
            ),
        ),
      )
    }

  val plans = if (!overview?.plans.isNullOrEmpty()) overview!!.plans else fallbackPlans
  var selectedPlanCode by remember(plans) { mutableStateOf(plans.firstOrNull()?.code ?: "pro_monthly") }
  var voucherInput by remember { mutableStateOf("") }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(BagiRataColors.Background)
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding(),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 18.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Top close bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(
            imageVector = Icons.Default.WorkspacePremium,
            contentDescription = null,
            tint = BagiRataColors.BrandCoral,
            modifier = Modifier.size(24.dp),
          )
          Text(
            text = "BagiRata Pro",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = BagiRataColors.TextPrimary,
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.White),
        ) {
          Icon(Icons.Default.Close, contentDescription = "Tutup", tint = BagiRataColors.TextPrimary, modifier = Modifier.size(20.dp))
        }
      }

      // Quota exhausted trigger banner if applicable
      if (!uiState.upgradeTriggerReason.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = BagiRataColors.AmberBg,
          border = BorderStroke(1.dp, BagiRataColors.AmberWarn.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = uiState.upgradeTriggerReason,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF92400E),
            modifier = Modifier.padding(14.dp),
          )
        }
      }

      // Vibrant Pro Hero Card
      Surface(
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(
                Brush.linearGradient(
                  colors = listOf(BagiRataColors.BrandBlueDeep, BagiRataColors.EmeraldPrimary, BagiRataColors.BrandCoral)
                )
              )
              .padding(20.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
              shape = RoundedCornerShape(50),
              color = Color.White.copy(alpha = 0.22f),
            ) {
              Text(
                text = if (isPro) "PAKET PRO AKTIF" else "UPGRADE KUOTA AI",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
            Text(
              text = if (isPro) "Nikmati Kuota AI Super Lega!" else "Scan & Rekam Tanpa Batas Harian yang Sempit",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
            )
            Text(
              text =
                if (isPro) {
                  val exp = overview?.activeExpiresAt?.take(10) ?: user?.planExpiresAt?.take(10)
                  if (exp != null) "Aktif hingga $exp • Kuota ${user?.dailyAiLimit ?: 300} request/hari."
                  else "Akun Pro Anda aktif dengan ${user?.dailyAiLimit ?: 300} request AI/hari."
                } else {
                  "Dapatkan 300–500 request AI/hari untuk Scan Struk, Rekam Audio, Auto-Mapping, dan Catatan WA tanpa perlu API Key."
                },
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.92f),
            )

            if (quota != null) {
              Spacer(modifier = Modifier.height(4.dp))
              val progress = (quota.used.toFloat() / quota.limit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("Pemakaian hari ini", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                  Text(
                    "${quota.used} / ${quota.limit} (sisa ${quota.remaining})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                  )
                }
                LinearProgressIndicator(
                  progress = { progress },
                  modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                  color = Color.White,
                  trackColor = Color.White.copy(alpha = 0.25f),
                )
              }
            }
          }
        }
      }

      // Status / Feedback banner
      if (!uiState.subscriptionMessage.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = BagiRataColors.SuccessBg,
          border = BorderStroke(1.dp, BagiRataColors.SuccessGreen.copy(alpha = 0.3f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = uiState.subscriptionMessage,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF166534),
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      if (!uiState.subscriptionError.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = BagiRataColors.ErrorBg,
          border = BorderStroke(1.dp, BagiRataColors.ErrorSoft.copy(alpha = 0.3f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = uiState.subscriptionError,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = BagiRataColors.ErrorSoft,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      // 1-Tap 7-Day Free Trial CTA (when eligible)
      if (!isPro && (overview?.canClaimTrial ?: true)) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = BagiRataColors.BrandCoralSoft,
          border = BorderStroke(1.5.dp, BagiRataColors.BrandCoral.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BagiRataColors.BrandCoral, modifier = Modifier.size(20.dp))
              Text(
                text = "Coba Pro ${overview?.trialDays ?: 7} Hari Gratis!",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = BagiRataColors.TextPrimary,
              )
            }
            Text(
              text = "Langsung aktif sekarang (300 request AI/hari) tanpa kartu kredit. Cocok untuk langsung lanjut split bill!",
              style = MaterialTheme.typography.bodySmall,
              color = BagiRataColors.TextMuted,
            )
            Button(
              onClick = onClaimTrial,
              enabled = !uiState.isSubscriptionLoading,
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.BrandCoral, contentColor = Color.White),
              modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
              if (uiState.isSubscriptionLoading) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
              }
              Text("Aktifkan Uji Coba Gratis 7 Hari", fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // Subscription Plan Cards
      Text(
        text = "Pilih Paket BagiRata Pro",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = BagiRataColors.TextPrimary,
      )

      plans.forEach { plan ->
        val selected = selectedPlanCode == plan.code
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
          shadowElevation = if (selected) 6.dp else 1.dp,
          border =
            BorderStroke(
              width = if (selected) 2.dp else 1.dp,
              color = if (selected) BagiRataColors.EmeraldPrimary else BagiRataColors.BorderSubtle,
            ),
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .clickable { selectedPlanCode = plan.code },
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = plan.name,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = BagiRataColors.TextPrimary,
                )
                Text(
                  text = "${Formatters.formatRupiah(plan.priceIdr)} / ${if (plan.durationDays >= 360) "tahun" else "bulan"}",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.ExtraBold,
                  color = BagiRataColors.EmeraldPrimary,
                )
              }
              if (plan.badge.isNotBlank()) {
                Surface(
                  shape = RoundedCornerShape(50),
                  color = if (selected) BagiRataColors.EmeraldDeep else BagiRataColors.BrandCoralSoft,
                ) {
                  Text(
                    text = plan.badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) BagiRataColors.EmeraldPrimary else BagiRataColors.BrandCoral,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
            }

            plan.features.forEach { feat ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.CheckCircle,
                  contentDescription = null,
                  tint = BagiRataColors.SuccessGreen,
                  modifier = Modifier.size(16.dp),
                )
                Text(text = feat, style = MaterialTheme.typography.bodySmall, color = BagiRataColors.TextMuted)
              }
            }
          }
        }
      }

      Button(
        onClick = { onRequestUpgrade(selectedPlanCode) },
        enabled = !uiState.isSubscriptionLoading,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
        contentPadding = PaddingValues(vertical = 14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Ajukan Upgrade Paket Pilihan",
          fontWeight = FontWeight.Bold,
          fontSize = 15.sp,
        )
      }

      // Voucher Redeem Section
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, BagiRataColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.ConfirmationNumber, contentDescription = null, tint = BagiRataColors.EmeraldPrimary, modifier = Modifier.size(18.dp))
            Text(
              text = "Punya Kode Voucher Pro?",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = BagiRataColors.TextPrimary,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = voucherInput,
              onValueChange = { voucherInput = it.uppercase() },
              placeholder = { Text("Masukkan kode voucher") },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f),
            )
            Button(
              onClick = {
                onRedeemVoucher(voucherInput)
                voucherInput = ""
              },
              enabled = !uiState.isSubscriptionLoading && voucherInput.trim().length >= 4,
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
              modifier = Modifier.height(54.dp),
            ) {
              Text("Tukar", fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      if (isPro) {
        OutlinedButton(
          onClick = onCancelPro,
          enabled = !uiState.isSubscriptionLoading,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Batalkan Langganan Pro", color = BagiRataColors.ErrorSoft, fontWeight = FontWeight.SemiBold)
        }
      }

      // Subtle BYOK escape hatch
      TextButton(
        onClick = onOpenAdvancedByok,
        modifier = Modifier.align(Alignment.CenterHorizontally),
      ) {
        Text(
          text = "Atau pakai API Key pribadi di Profil → Opsi Lanjutan",
          style = MaterialTheme.typography.labelSmall,
          color = BagiRataColors.TextMuted,
        )
      }

      Spacer(modifier = Modifier.height(10.dp))
    }
  }
}
