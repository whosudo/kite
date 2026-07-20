package com.example.myapp.ui.theme

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.myapp.AppConfig
import com.example.myapp.themePresets

private fun parseColorOrNull(hex: String): Color? {
    return try {
        Color(AndroidColor.parseColor(hex))
    } catch (_: Exception) { null }
}

@Composable
fun MyAppTheme(
    appConfig: AppConfig = AppConfig(),
    content: @Composable () -> Unit
) {
    val darkTheme = if (appConfig.followSystemTheme) isSystemInDarkTheme() else appConfig.isDarkMode

    val colorScheme = when {
        appConfig.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> {
            val preset = themePresets.find { it.id == appConfig.themeId }
            val isCustom = appConfig.themeId == "custom"
            val cPrimary = appConfig.customPrimary
            val cSecondary = appConfig.customSecondary
            val cSurface = appConfig.customSurface
            // 浅色主题颜色
            val lightPrimaryHex = if (isCustom && cPrimary.isNotEmpty()) cPrimary else preset?.lightPrimary ?: "#7C4DFF"
            val lightSecondaryHex = if (isCustom && cSecondary.isNotEmpty()) cSecondary else preset?.lightSecondary ?: ""
            val lightTertiaryHex = preset?.lightTertiary ?: ""
            val lightSurfaceHex = if (isCustom && cSurface.isNotEmpty()) cSurface else preset?.lightSurface ?: "#FFFFFF"

            // 深色主题颜色
            val darkPrimaryHex = if (isCustom && cPrimary.isNotEmpty()) cPrimary else preset?.darkPrimary ?: "#B388FF"
            val darkSecondaryHex = if (isCustom && cSecondary.isNotEmpty()) cSecondary else preset?.darkSecondary ?: ""
            val darkTertiaryHex = preset?.darkTertiary ?: ""
            val darkSurfaceHex = if (isCustom && cSurface.isNotEmpty()) cSurface else preset?.darkSurface ?: "#1E1E2E"

            val lightPrimary = parseColorOrNull(lightPrimaryHex) ?: Color(0xFF7C4DFF)
            val lightSecondary = parseColorOrNull(lightSecondaryHex) ?: lightPrimary.copy(alpha = 0.6f)
            val lightTertiary = parseColorOrNull(lightTertiaryHex) ?: lightPrimary.copy(alpha = 0.4f)
            val lightSurface = parseColorOrNull(lightSurfaceHex) ?: Color(0xFFFFFFFF)

            val darkPrimary = parseColorOrNull(darkPrimaryHex) ?: Color(0xFFB388FF)
            val darkSecondary = parseColorOrNull(darkSecondaryHex) ?: darkPrimary.copy(alpha = 0.7f)
            val darkTertiary = parseColorOrNull(darkTertiaryHex) ?: darkPrimary.copy(alpha = 0.5f)
            val darkSurface = parseColorOrNull(darkSurfaceHex) ?: Color(0xFF1E1E2E)

            if (darkTheme) {
                darkColorScheme(
                    primary = darkPrimary,
                    onPrimary = Color(0xFFFFFFFF),
                    secondary = darkSecondary,
                    onSecondary = Color(0xFFFFFFFF),
                    tertiary = darkTertiary,
                    onTertiary = Color(0xFFFFFFFF),
                    surface = darkSurface,
                    onSurface = Color(0xFFE0E0E0),
                    surfaceVariant = darkSurface.copy(alpha = 0.08f),
                    background = darkSurface,
                    onBackground = Color(0xFFE0E0E0),
                    outline = darkPrimary.copy(alpha = 0.3f),
                    outlineVariant = darkPrimary.copy(alpha = 0.15f),
                    errorContainer = Color(0xFF930000),
                    onErrorContainer = Color(0xFFFFB4A2)
                )
            } else {
                lightColorScheme(
                    primary = lightPrimary,
                    onPrimary = Color(0xFFFFFFFF),
                    secondary = lightSecondary,
                    onSecondary = Color(0xFFFFFFFF),
                    tertiary = lightTertiary,
                    onTertiary = Color(0xFFFFFFFF),
                    surface = lightSurface,
                    onSurface = Color(0xFF1C1B1F),
                    surfaceVariant = lightPrimary.copy(alpha = 0.08f),
                    background = lightSurface,
                    onBackground = Color(0xFF1C1B1F),
                    outline = lightPrimary.copy(alpha = 0.3f),
                    outlineVariant = lightPrimary.copy(alpha = 0.15f),
                    errorContainer = Color(0xFFFFEEEE),
                    onErrorContainer = Color(0xFFD32F2F)
                )
            }
        }
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val customBarColor = if (appConfig.statusBarColor.isNotEmpty()) {
                try { AndroidColor.parseColor(appConfig.statusBarColor) } catch (_: Exception) { AndroidColor.TRANSPARENT }
            } else AndroidColor.TRANSPARENT
            window.statusBarColor = customBarColor
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
