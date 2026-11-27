package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val BabyAiDarkColorScheme =
  darkColorScheme(
    primary = ArcCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = ArcCyanDim,
    onPrimaryContainer = HudTextPrimary,
    secondary = ArcGold,
    onSecondary = ObsidianVoid,
    secondaryContainer = HudSurfaceElevated,
    onSecondaryContainer = HudTextPrimary,
    tertiary = ArcCyanSoft,
    background = ObsidianVoid,
    onBackground = HudTextPrimary,
    surface = HudSurface,
    onSurface = HudTextPrimary,
    surfaceVariant = HudSurfaceElevated,
    onSurfaceVariant = HudTextSecondary,
    outline = HudBorder,
    error = CrimsonAlert,
    onError = HudTextPrimary,
  )

@Composable
fun BabyAiTheme(content: @Composable () -> Unit) {
  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
      }
    }
  }

  MaterialTheme(colorScheme = BabyAiDarkColorScheme, typography = Typography, content = content)
}
