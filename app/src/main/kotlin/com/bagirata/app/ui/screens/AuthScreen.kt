package com.bagirata.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bagirata.app.R
import com.bagirata.app.auth.GoogleSignInHelper
import com.bagirata.app.ui.BagiRataUiState
import com.bagirata.app.ui.theme.BagiRataColors
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
  uiState: BagiRataUiState,
  onLogin: (email: String, password: String) -> Unit,
  onRegister: (name: String, email: String, password: String) -> Unit,
  onGoogleIdToken: (idToken: String) -> Unit,
  onLocalAuthError: (String) -> Unit,
  onContinueAsGuest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var isRegisterMode by remember { mutableStateOf(false) }
  var name by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var isGoogleBusy by remember { mutableStateOf(false) }

  val isBusy = uiState.isAuthLoading || isGoogleBusy
  val canSubmit =
    !isBusy &&
      email.isNotBlank() &&
      password.length >= 6 &&
      (!isRegisterMode || name.trim().length >= 2)

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(Color(0xFFF5FAFF), Color(0xFFF3F6FB), Color(0xFFFFF8F2))
          )
        ),
  ) {
    // Ambient glowing brand mesh orbs matching BagiRata Blue & Coral identity
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0x3838BDF8), Color.Transparent),
            center = Offset(size.width * 0.88f, size.height * 0.08f),
            radius = size.width * 0.65f,
          ),
        radius = size.width * 0.65f,
        center = Offset(size.width * 0.88f, size.height * 0.08f),
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0x2EFB7185), Color.Transparent),
            center = Offset(size.width * 0.12f, size.height * 0.16f),
            radius = size.width * 0.55f,
          ),
        radius = size.width * 0.55f,
        center = Offset(size.width * 0.12f, size.height * 0.16f),
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0x1FF97316), Color.Transparent),
            center = Offset(size.width * 0.85f, size.height * 0.88f),
            radius = size.width * 0.6f,
          ),
        radius = size.width * 0.6f,
        center = Offset(size.width * 0.85f, size.height * 0.88f),
      )
    }

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .imePadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Spacer(modifier = Modifier.height(4.dp))

      // 1. Brand Logo + Editorial Welcome Headline
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.bagirata_logo),
          contentDescription = "BagiRata",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxWidth(0.62f).height(52.dp),
        )

        Text(
          text = if (isRegisterMode) "Buat Akun BagiRata" else "Selamat Datang Kembali",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.ExtraBold,
          color = BagiRataColors.TextPrimary,
          textAlign = TextAlign.Center,
        )

        Text(
          text = "Patungan makin cepat dengan AI Cloud gratis & backup riwayat otomatis.",
          style = MaterialTheme.typography.bodySmall,
          color = BagiRataColors.TextMuted,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 10.dp),
        )
      }

      // 2. Compact Feature Highlight Pills
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
      ) {
        FeatureMiniPill(
          icon = Icons.Default.AutoAwesome,
          label = "Cloud AI Gratis",
          tint = BagiRataColors.EmeraldPrimary,
          bgColor = Color(0xFFE0F2FE),
        )
        FeatureMiniPill(
          icon = Icons.Default.CloudDone,
          label = "Auto Sync",
          tint = BagiRataColors.BrandCoral,
          bgColor = Color(0xFFFFF1E6),
        )
        FeatureMiniPill(
          icon = Icons.AutoMirrored.Filled.ReceiptLong,
          label = "Scan Instan",
          tint = BagiRataColors.SuccessGreen,
          bgColor = Color(0xFFDCFCE7),
        )
      }

      // 3. Elevated Frosted-White Auth Card
      Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.White.copy(alpha = 0.96f),
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, Color(0xFFE6EEF8)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Sleek Pill Segmented Control (Masuk | Daftar Baru)
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFEEF4FA))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            AuthSegmentTab(
              label = "Masuk",
              selected = !isRegisterMode,
              onClick = { isRegisterMode = false },
              modifier = Modifier.weight(1f),
            )
            AuthSegmentTab(
              label = "Daftar Baru",
              selected = isRegisterMode,
              onClick = { isRegisterMode = true },
              modifier = Modifier.weight(1f),
            )
          }

          val fieldColors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = Color.White,
              unfocusedContainerColor = Color(0xFFF8FAFC),
              focusedBorderColor = BagiRataColors.EmeraldPrimary,
              unfocusedBorderColor = Color(0xFFE2E8F0),
              focusedLeadingIconColor = BagiRataColors.EmeraldPrimary,
              unfocusedLeadingIconColor = BagiRataColors.TextMuted,
            )

          AnimatedVisibility(
            visible = isRegisterMode,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
          ) {
            OutlinedTextField(
              value = name,
              onValueChange = { name = it },
              label = { Text("Nama Lengkap") },
              placeholder = { Text("Contoh: Rizky Pristian") },
              leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
              singleLine = true,
              enabled = !isBusy,
              shape = RoundedCornerShape(16.dp),
              colors = fieldColors,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            placeholder = { Text("nama@email.com") },
            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            placeholder = { Text(if (isRegisterMode) "Minimal 6 karakter" else "Masukkan password") },
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
            trailingIcon = {
              IconButton(onClick = { showPassword = !showPassword }) {
                Icon(
                  imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = if (showPassword) "Sembunyikan password" else "Lihat password",
                  tint = BagiRataColors.TextMuted,
                )
              }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
          )

          if (!uiState.authError.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = BagiRataColors.ErrorBg,
              border = BorderStroke(1.dp, BagiRataColors.ErrorSoft.copy(alpha = 0.25f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = uiState.authError,
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.ErrorSoft,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(12.dp),
              )
            }
          }

          // Vibrant Brand Gradient Primary Button
          val primaryGradient =
            if (canSubmit) {
              Brush.horizontalGradient(
                colors = listOf(BagiRataColors.BrandBlueDeep, BagiRataColors.EmeraldPrimary, Color(0xFF0EA5E9))
              )
            } else {
              Brush.horizontalGradient(
                colors = listOf(Color(0xFF94A3B8), Color(0xFFCBD5E1))
              )
            }

          Button(
            onClick = {
              if (isRegisterMode) {
                onRegister(name, email, password)
              } else {
                onLogin(email, password)
              }
            },
            enabled = canSubmit,
            shape = RoundedCornerShape(16.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                contentColor = Color.White,
                disabledContentColor = Color.White.copy(alpha = 0.9f),
              ),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .fillMaxSize()
                  .clip(RoundedCornerShape(16.dp))
                  .background(primaryGradient),
              contentAlignment = Alignment.Center,
            ) {
              if (uiState.isAuthLoading) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(20.dp),
                  )
                  Text("Memproses...", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                }
              } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = if (isRegisterMode) "Daftar & Mulai Sekarang" else "Masuk ke Akun",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color.White,
                  )
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }

          // Divider
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
          ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFE2E8F0))
            Text(
              text = "atau masuk cepat",
              style = MaterialTheme.typography.labelSmall,
              color = BagiRataColors.TextMuted,
              fontWeight = FontWeight.Medium,
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFE2E8F0))
          }

          // Official-style Elevated Google Sign-In Button with 4-Color Google "G" Logo
          Surface(
            onClick = {
              if (isBusy) return@Surface
              isGoogleBusy = true
              scope.launch {
                val res =
                  GoogleSignInHelper.requestGoogleIdToken(
                    context = context,
                    webClientId = uiState.authSession.effectiveGoogleWebClientId,
                  )
                isGoogleBusy = false
                res
                  .onSuccess { idToken -> onGoogleIdToken(idToken) }
                  .onFailure { err ->
                    onLocalAuthError(err.localizedMessage ?: "Gagal masuk dengan Google")
                  }
              }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, Color(0xFFDCE4EE)),
            modifier = Modifier.fillMaxWidth().height(52.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              if (isGoogleBusy) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = BagiRataColors.EmeraldPrimary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = "Menghubungkan Google...",
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 15.sp,
                  color = BagiRataColors.TextPrimary,
                )
              } else {
                Image(
                  painter = painterResource(id = R.drawable.ic_google_g),
                  contentDescription = "Google",
                  modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                  text = "Lanjutkan dengan Google",
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.sp,
                  color = Color(0xFF1E293B),
                )
              }
            }
          }
        }
      }

      // 4. Trust & Guest Mode Footer
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(BagiRataColors.EmeraldDeep),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Default.Shield,
              contentDescription = null,
              tint = BagiRataColors.EmeraldPrimary,
              modifier = Modifier.size(17.dp),
            )
          }
          Text(
            text = "Data Guest lokal tetap aman & otomatis digabungkan saat Anda login kapan saja.",
            style = MaterialTheme.typography.labelSmall,
            color = BagiRataColors.TextMuted,
            lineHeight = 16.sp,
          )
        }
      }

      Surface(
        onClick = onContinueAsGuest,
        enabled = !isBusy,
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "Masuk nanti • Pakai Guest Mode",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = BagiRataColors.TextMuted,
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}

@Composable
private fun AuthSegmentTab(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = if (selected) Color.White else Color.Transparent,
    shadowElevation = if (selected) 3.dp else 0.dp,
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onClick,
        ),
  ) {
    Box(
      modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) BagiRataColors.EmeraldPrimary else BagiRataColors.TextMuted,
      )
    }
  }
}

@Composable
private fun FeatureMiniPill(
  icon: ImageVector,
  label: String,
  tint: Color,
  bgColor: Color,
) {
  Surface(
    shape = RoundedCornerShape(50),
    color = bgColor.copy(alpha = 0.9f),
    border = BorderStroke(1.dp, tint.copy(alpha = 0.16f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = tint,
      )
    }
  }
}
