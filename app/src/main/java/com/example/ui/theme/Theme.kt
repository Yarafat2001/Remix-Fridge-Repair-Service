package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class AppExtendedColors(
  val successBg: Color,
  val successFg: Color,
  val warningBg: Color,
  val warningFg: Color,
  val dangerBg: Color,
  val dangerFg: Color,
  val infoChipBg: Color,
  val infoChipFg: Color,
)

private val LightExtendedColors = AppExtendedColors(
  successBg = SuccessContainer,
  successFg = SuccessEmerald,
  warningBg = WarningContainer,
  warningFg = WarningAmber,
  dangerBg = CrimsonContainer,
  dangerFg = MascotCrimson,
  infoChipBg = GlacierContainer,
  infoChipFg = GlacierTeal,
)

private val DarkExtendedColors = AppExtendedColors(
  successBg = DarkSuccessContainer,
  successFg = DarkSuccessEmerald,
  warningBg = DarkWarningContainer,
  warningFg = DarkWarningAmber,
  dangerBg = DarkCrimsonContainer,
  dangerFg = DarkCrimsonFg,
  infoChipBg = Color(0xFF103846),
  infoChipFg = DarkGlacierTeal,
)

val LocalAppColors = staticCompositionLocalOf { LightExtendedColors }

@Composable
fun appColors(): AppExtendedColors = LocalAppColors.current

private val DarkColorScheme = darkColorScheme(
  primary = DarkFrostPrimary,
  onPrimary = DarkOnFrostPrimary,
  primaryContainer = DarkFrostContainer,
  onPrimaryContainer = FrostContainer,
  secondary = DarkGlacierTeal,
  onSecondary = OnGlacierContainer,
  secondaryContainer = Color(0xFF103846),
  onSecondaryContainer = GlacierContainer,
  tertiary = DarkCrimsonFg,
  onTertiary = Color(0xFF410002),
  tertiaryContainer = DarkCrimsonContainer,
  onTertiaryContainer = DarkCrimsonFg,
  background = DarkIceBackground,
  onBackground = DarkTextPrimary,
  surface = DarkIceSurface,
  onSurface = DarkTextPrimary,
  surfaceVariant = DarkFrostSurface,
  onSurfaceVariant = DarkTextSecondary,
  outline = MutedSlate,
)

private val LightColorScheme = lightColorScheme(
  primary = FrostCobalt,
  onPrimary = OnFrostCobalt,
  primaryContainer = FrostContainer,
  onPrimaryContainer = OnFrostContainer,
  secondary = GlacierTeal,
  onSecondary = OnGlacierTeal,
  secondaryContainer = GlacierContainer,
  onSecondaryContainer = OnGlacierContainer,
  tertiary = MascotCrimson,
  onTertiary = OnMascotCrimson,
  tertiaryContainer = CrimsonContainer,
  onTertiaryContainer = OnCrimsonContainer,
  background = IceBackground,
  onBackground = DarkSlateInk,
  surface = PureSurface,
  onSurface = DarkSlateInk,
  surfaceVariant = SoftFrostSurface,
  onSurfaceVariant = MutedSlate,
  outline = OutlineFrost,
)

val AppShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(24.dp),
)

@Composable
fun ParvezFridgeTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors

  CompositionLocalProvider(LocalAppColors provides extended) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      shapes = AppShapes,
      content = content,
    )
  }
}
