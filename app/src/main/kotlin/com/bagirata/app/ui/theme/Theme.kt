package com.bagirata.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

/**
 * Modern Fintech Light Mode palette harmonized with BagiRata's transparent Blue & Coral brand identity.
 */
object BagiRataColors {
  val Background = Color(0xFFF3F6FB)
  val SurfaceCard = Color(0xFFFFFFFF)
  val SurfaceElevated = Color(0xFFEBF2FA)
  val BorderSubtle = Color(0xFFE2E8F0)

  // Brand Blue & Coral spectrum (matching transparent LOGO.png / ICON.png)
  val EmeraldPrimary = Color(0xFF0284C7) // Primary Brand Electric Blue
  val BrandBlueLight = Color(0xFF38BDF8)
  val BrandBlueDeep = Color(0xFF0369A1)
  val EmeraldDeep = Color(0xFFE0F2FE) // Soft sky pill/tint

  val BrandCoral = Color(0xFFF97316) // Vibrant Coral Orange
  val BrandCoralEnd = Color(0xFFFB7185) // Warm rose-coral gradient end
  val BrandCoralSoft = Color(0xFFFFF4EC) // Soft peach card surface

  val SuccessGreen = Color(0xFF16A34A) // Vibrant WhatsApp / Sent emerald
  val SuccessBg = Color(0xFFDCFCE7) // Soft mint success tint

  val CyanAccent = Color(0xFF0284C7)
  val TextPrimary = Color(0xFF0F172A)
  val TextMuted = Color(0xFF64748B)
  val OnPrimary = Color(0xFFFFFFFF)

  val AmberWarn = Color(0xFFD97706)
  val AmberBg = Color(0xFFFEF3C7)
  val ErrorSoft = Color(0xFFDC2626)
  val ErrorBg = Color(0xFFFEE2E2)

  private val avatarPalette =
    listOf(
      Color(0xFF0284C7), // Sky Blue
      Color(0xFFF97316), // Coral Orange
      Color(0xFF16A34A), // Emerald
      Color(0xFF7C3AED), // Violet
      Color(0xFF0D9488), // Teal
      Color(0xFFE11D48), // Rose
    )

  fun avatarColorFor(name: String): Color {
    val idx = abs(name.trim().lowercase().hashCode()) % avatarPalette.size
    return avatarPalette[idx]
  }
}

private val CleanLightColorScheme =
  lightColorScheme(
    primary = BagiRataColors.EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = BagiRataColors.EmeraldDeep,
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = BagiRataColors.BrandCoral,
    onSecondary = Color.White,
    secondaryContainer = BagiRataColors.BrandCoralSoft,
    onSecondaryContainer = Color(0xFF9A3412),
    tertiary = BagiRataColors.SuccessGreen,
    onTertiary = Color.White,
    background = BagiRataColors.Background,
    onBackground = BagiRataColors.TextPrimary,
    surface = BagiRataColors.SurfaceCard,
    onSurface = BagiRataColors.TextPrimary,
    surfaceVariant = BagiRataColors.SurfaceElevated,
    onSurfaceVariant = BagiRataColors.TextMuted,
    outline = BagiRataColors.BorderSubtle,
    error = BagiRataColors.ErrorSoft,
    onError = Color.White,
    errorContainer = BagiRataColors.ErrorBg,
    onErrorContainer = Color(0xFF991B1B),
  )

@Composable
fun BagiRataTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = CleanLightColorScheme,
    typography = Typography,
    content = content,
  )
}
