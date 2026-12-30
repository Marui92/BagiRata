package com.bagirata.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Clean Light Mode palette harmonized with BagiRata's Blue & Coral brand identity (ICON.png / LOGO.png).
 */
object BagiRataColors {
  val Background = Color(0xFFF6F8FC)
  val SurfaceCard = Color(0xFFFFFFFF)
  val SurfaceElevated = Color(0xFFEEF4FA)
  val BorderSubtle = Color(0xFFDCE4EF)

  // Brand & Semantic accents (WCAG-AA contrast on Light Mode)
  val EmeraldPrimary = Color(0xFF0284C7) // Brand Electric Blue primary
  val EmeraldDeep = Color(0xFFE0F2FE) // Soft sky tint surface
  val BrandCoral = Color(0xFFF97316) // Brand Coral Orange accent
  val SuccessGreen = Color(0xFF059669) // WhatsApp & Sent success emerald
  val SuccessBg = Color(0xFFECFDF5) // Soft mint success tint
  val LogoNavy = Color(0xFF0B1120) // Matches LOGO.png dark navy frame seamlessly

  val CyanAccent = Color(0xFF0369A1) // Crisp readable deep blue accent
  val TextPrimary = Color(0xFF0F172A) // Deep charcoal slate
  val TextMuted = Color(0xFF475569) // Clean medium slate
  val OnPrimary = Color(0xFFFFFFFF) // Pure white on solid primary buttons

  val AmberWarn = Color(0xFFD97706)
  val AmberBg = Color(0xFFFEF3C7)
  val ErrorSoft = Color(0xFFDC2626)
  val ErrorBg = Color(0xFFFEE2E2)
}

private val CleanLightColorScheme =
  lightColorScheme(
    primary = BagiRataColors.EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = BagiRataColors.EmeraldDeep,
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = BagiRataColors.BrandCoral,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEDD5),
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
