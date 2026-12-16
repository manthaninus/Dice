package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme =
  darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
  )

@Immutable
data class DiceColors(
  val tabletopGlow: Color,
  val tabletopVignette: Color,
  val dieFaceBright: Color,
  val dieFaceShade: Color,
  val dieEdgeShade: Color,
  val dieSpecular: Color,
  val diePipDefault: Color,
  val diePipAce: Color,
  val diePipHighlight: Color,
  val dieShadow: Color,
)

private val LightDiceColors =
  DiceColors(
    tabletopGlow = Color(0xFFFFFFFF),
    tabletopVignette = Color(0xFFEBE4D6),
    dieFaceBright = Color(0xFFFFFEFA),
    dieFaceShade = Color(0xFFE6DFD0),
    dieEdgeShade = Color(0xFFCEC5B4),
    dieSpecular = Color(0xFFFFFFFF),
    diePipDefault = Color(0xFF1D222D),
    diePipAce = Color(0xFFD94E34),
    diePipHighlight = Color(0x88FFFFFF),
    dieShadow = Color(0x34181D29),
  )

private val DarkDiceColors =
  DiceColors(
    tabletopGlow = Color(0xFF232D3F),
    tabletopVignette = Color(0xFF0C1017),
    dieFaceBright = Color(0xFFF7F3EA),
    dieFaceShade = Color(0xFFD1C9BA),
    dieEdgeShade = Color(0xFFB3AA9A),
    dieSpecular = Color(0xFFFFFDF9),
    diePipDefault = Color(0xFF171C27),
    diePipAce = Color(0xFFE0573C),
    diePipHighlight = Color(0x66FFFFFF),
    dieShadow = Color(0x7005080E),
  )

val LocalDiceColors = staticCompositionLocalOf { LightDiceColors }

@Composable
fun DiceTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val diceColors = if (darkTheme) DarkDiceColors else LightDiceColors

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        val insetsController = WindowCompat.getInsetsController(window, view)
        insetsController.isAppearanceLightStatusBars = !darkTheme
        insetsController.isAppearanceLightNavigationBars = !darkTheme
      }
    }
  }

  androidx.compose.runtime.CompositionLocalProvider(LocalDiceColors provides diceColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = DiceTypography,
      content = content,
    )
  }
}
