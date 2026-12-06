package com.countdown.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.countdown.app.model.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F6FED), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF), onPrimaryContainer = Color(0xFF0B1B3F),
    secondaryContainer = Color(0xFFE3E9F8), onSecondaryContainer = Color(0xFF1D1D1B),
    background = Color(0xFFF6F5F1), onBackground = Color(0xFF1D1D1B),
    surface = Color(0xFFF6F5F1), onSurface = Color(0xFF1D1D1B),
    surfaceVariant = Color(0xFFFFFFFF), onSurfaceVariant = Color(0xFF76746C),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFEFEDE6),
    outline = Color(0xFFB9B6AB), outlineVariant = Color(0xFFE4E2DA),
    error = Color(0xFFC0392B)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7AA2FF), onPrimary = Color(0xFF0B1B3F),
    primaryContainer = Color(0xFF26396B), onPrimaryContainer = Color(0xFFDCE6FF),
    secondaryContainer = Color(0xFF2B3550), onSecondaryContainer = Color(0xFFF1EFE8),
    background = Color(0xFF141413), onBackground = Color(0xFFF1EFE8),
    surface = Color(0xFF141413), onSurface = Color(0xFFF1EFE8),
    surfaceVariant = Color(0xFF1F1F1D), onSurfaceVariant = Color(0xFF9A978C),
    surfaceContainer = Color(0xFF1F1F1D), surfaceContainerHigh = Color(0xFF262624),
    surfaceContainerHighest = Color(0xFF2E2E2B),
    outline = Color(0xFF55534C), outlineVariant = Color(0xFF33322E),
    error = Color(0xFFFF7B6B)
)

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

@Composable
fun AppTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val c = WindowCompat.getInsetsController(window, view)
            c.isAppearanceLightStatusBars = !dark
            c.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
