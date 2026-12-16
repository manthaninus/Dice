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
  val dieFaceBright: Color,
  val dieFaceShade: Color,
  val dieEdgeBorder: Color,
  val diePipDefault: Color,
  val diePipAce: Color,
  val dieShadow: Color,
)

private val LightDiceColors =
  DiceColors(
    tabletopGlow = Color(0xFFFFFFFF),
    dieFaceBright = Color(0xFFFFFEFA),
    dieFaceShade = Color(0xFFE7E0D3),
    dieEdgeBorder = Color(0xFFD5CCBD),
    diePipDefault = Color(0xFF1F2430),
    diePipAce = Color(0xFFD94E34),
    dieShadow = Color(0x301B202C),
  )

private val DarkDiceColors =
  DiceColors(
    tabletopGlow = Color(0xFF222B3B),
    dieFaceBright = Color(0xFFF6F2E9),
    dieFaceShade = Color(0xFFD2CBBF),
    dieEdgeBorder = Color(0xFFBEB6A8),
    diePipDefault = Color(0xFF1A202B),
    diePipAce = Color(0xFFD94E34),
    dieShadow = Color(0x6606090F),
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
