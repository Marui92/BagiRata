package com.bagirata.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object BagiRataColors {
  val Background = Color(0xFF0A0F14)
  val SurfaceCard = Color(0xFF121A22)
  val SurfaceElevated = Color(0xFF18222C)
  val BorderSubtle = Color(0xFF22313F)
  val EmeraldPrimary = Color(0xFF00E599)
  val EmeraldDeep = Color(0xFF003824)
  val CyanAccent = Color(0xFF38BDF8)
  val TextPrimary = Color(0xFFF1F5F9)
  val TextMuted = Color(0xFF94A3B8)
  val AmberWarn = Color(0xFFFBBF24)
  val AmberBg = Color(0xFF33260F)
  val ErrorSoft = Color(0xFFF87171)
  val ErrorBg = Color(0xFF3B1518)
}

private val FuturisticDarkColorScheme =
  darkColorScheme(
    primary = BagiRataColors.EmeraldPrimary,
    onPrimary = Color(0xFF002416),
    primaryContainer = Color(0xFF0B2E22),
    onPrimaryContainer = Color(0xFF8FFFD1),
    secondary = BagiRataColors.CyanAccent,
    onSecondary = Color(0xFF002538),
    secondaryContainer = Color(0xFF0F293A),
    onSecondaryContainer = Color(0xFFBAE6FD),
    background = BagiRataColors.Background,
    onBackground = BagiRataColors.TextPrimary,
    surface = BagiRataColors.SurfaceCard,
    onSurface = BagiRataColors.TextPrimary,
    surfaceVariant = BagiRataColors.SurfaceElevated,
    onSurfaceVariant = BagiRataColors.TextMuted,
    outline = BagiRataColors.BorderSubtle,
    error = BagiRataColors.ErrorSoft,
    errorContainer = BagiRataColors.ErrorBg,
    onErrorContainer = Color(0xFFFECACA),
  )

@Composable
fun BagiRataTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = FuturisticDarkColorScheme,
    typography = Typography,
    content = content,
  )
}
