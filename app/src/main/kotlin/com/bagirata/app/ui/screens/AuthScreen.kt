package com.bagirata.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(Color(0xFFF0F9FF), BagiRataColors.Background, Color(0xFFFFF7ED))
          )
        ),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Spacer(modifier = Modifier.height(6.dp))

      Image(
        painter = painterResource(id = R.drawable.bagirata_logo),
        contentDescription = "BagiRata",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth(0.68f).height(58.dp),
      )

      Text(
        text = "Masuk untuk Cloud Sync otomatis & kuota AI gratis tanpa ribet isi API Key.",
        style = MaterialTheme.typography.bodySmall,
        color = BagiRataColors.TextMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 12.dp),
      )

      Card(
        colors = CardDefaults.cardColors(containerColor = BagiRataColors.SurfaceCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = !isRegisterMode,
              onClick = { isRegisterMode = false },
              label = { Text("Masuk", fontWeight = FontWeight.Bold) },
              modifier = Modifier.weight(1f),
            )
            FilterChip(
              selected = isRegisterMode,
              onClick = { isRegisterMode = true },
              label = { Text("Daftar Baru", fontWeight = FontWeight.Bold) },
              modifier = Modifier.weight(1f),
            )
          }

          if (isRegisterMode) {
            OutlinedTextField(
              value = name,
              onValueChange = { name = it },
              label = { Text("Nama Lengkap") },
              leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
              singleLine = true,
              enabled = !isBusy,
              shape = RoundedCornerShape(14.dp),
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
            shape = RoundedCornerShape(14.dp),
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
                  contentDescription = null,
                )
              }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )

          if (!uiState.authError.isNullOrBlank()) {
            Box(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(BagiRataColors.ErrorBg)
                  .padding(12.dp),
            ) {
              Text(
                text = uiState.authError,
                style = MaterialTheme.typography.bodySmall,
                color = BagiRataColors.ErrorSoft,
              )
            }
          }

          Button(
            onClick = {
              if (isRegisterMode) {
                onRegister(name, email, password)
              } else {
                onLogin(email, password)
              }
            },
            enabled = !isBusy && email.isNotBlank() && password.length >= 6 && (!isRegisterMode || name.trim().length >= 2),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BagiRataColors.EmeraldPrimary, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(50.dp),
          ) {
            if (uiState.isAuthLoading) {
              CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Memproses...", fontWeight = FontWeight.Bold)
            } else {
              Text(
                text = if (isRegisterMode) "Daftar & Masuk" else "Masuk",
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
          ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = BagiRataColors.BorderSubtle)
            Text("atau", style = MaterialTheme.typography.labelSmall, color = BagiRataColors.TextMuted)
            HorizontalDivider(modifier = Modifier.weight(1f), color = BagiRataColors.BorderSubtle)
          }

          OutlinedButton(
            onClick = {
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
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            if (isGoogleBusy) {
              CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
            }
            Text("Masuk dengan Google", fontWeight = FontWeight.SemiBold, color = BagiRataColors.TextPrimary)
          }
        }
      }

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BagiRataColors.EmeraldDeep.copy(alpha = 0.6f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(Icons.Default.CloudDone, contentDescription = null, tint = BagiRataColors.EmeraldPrimary, modifier = Modifier.size(20.dp))
        Text(
          text = "Data lokal Guest tetap aman & otomatis digabungkan saat Anda login nanti.",
          style = MaterialTheme.typography.labelSmall,
          color = BagiRataColors.TextMuted,
        )
      }

      TextButton(
        onClick = onContinueAsGuest,
        enabled = !isBusy,
      ) {
        Text(
          text = "Lanjut tanpa login (Guest Mode)",
          fontWeight = FontWeight.SemiBold,
          color = BagiRataColors.TextMuted,
        )
      }
    }
  }
}
