package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PulseIrDarkColorScheme = darkColorScheme(
  primary = InfraredCrimson,
  onPrimary = InkPrimaryDark,
  primaryContainer = InfraredCrimsonContainer,
  onPrimaryContainer = InfraredCrimsonSoft,
  secondary = TelemetryCyan,
  onSecondary = ObsidianBase,
  secondaryContainer = TelemetryCyanContainer,
  onSecondaryContainer = TelemetryCyan,
  tertiary = ThermalAmber,
  onTertiary = ObsidianBase,
  tertiaryContainer = ThermalAmberContainer,
  onTertiaryContainer = ThermalAmber,
  background = ObsidianBase,
  onBackground = InkPrimaryDark,
  surface = ObsidianSurface,
  onSurface = InkPrimaryDark,
  surfaceVariant = ObsidianSurfaceElevated,
  onSurfaceVariant = InkSecondaryDark,
  surfaceContainerLowest = ObsidianBase,
  surfaceContainerLow = ObsidianSurface,
  surfaceContainer = ObsidianSurfaceElevated,
  surfaceContainerHigh = ObsidianButtonCap,
  outline = ObsidianOutline,
  outlineVariant = ObsidianOutlineSubtle,
)

private val PulseIrLightColorScheme = lightColorScheme(
  primary = InfraredCrimsonLight,
  onPrimary = SilverSurface,
  primaryContainer = InfraredCrimsonLightContainer,
  onPrimaryContainer = InfraredCrimsonLight,
  secondary = TelemetryCyanLight,
  onSecondary = SilverSurface,
  secondaryContainer = TelemetryCyanLightContainer,
  onSecondaryContainer = TelemetryCyanLight,
  tertiary = ThermalAmberLight,
  onTertiary = SilverSurface,
  tertiaryContainer = ThermalAmberLightContainer,
  onTertiaryContainer = ThermalAmberLight,
  background = SilverBase,
  onBackground = InkPrimaryLight,
  surface = SilverSurface,
  onSurface = InkPrimaryLight,
  surfaceVariant = SilverSurfaceElevated,
  onSurfaceVariant = InkSecondaryLight,
  surfaceContainerLowest = SilverSurface,
  surfaceContainerLow = SilverBase,
  surfaceContainer = SilverSurfaceElevated,
  surfaceContainerHigh = SilverButtonCap,
  outline = SilverOutline,
  outlineVariant = SilverSurfaceElevated,
)

val PulseIrShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun PulseIrTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) PulseIrDarkColorScheme else PulseIrLightColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = PulseIrTypography,
    shapes = PulseIrShapes,
    content = content,
  )
}
