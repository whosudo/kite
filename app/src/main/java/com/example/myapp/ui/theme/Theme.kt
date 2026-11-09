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

// Calm Paper 设计令牌：暖纸白 / 纯夜黑 + 靖蓝强调色，中性灰边框（不走 primary 淡化的老路）
private fun calmColorScheme(dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = Color(0xFF8D8EFF), onPrimary = Color(0xFF101113),
        primaryContainer = Color(0xFF222240), onPrimaryContainer = Color(0xFFB4B5FF),
        secondary = Color(0xFF8D8EFF), onSecondary = Color(0xFF101113),
        secondaryContainer = Color(0xFF222240), onSecondaryContainer = Color(0xFFB4B5FF),
        tertiary = Color(0xFF2DD4BF), onTertiary = Color(0xFF101113),
        background = Color(0xFF101113), onBackground = Color(0xFFF1F1EE),
        surface = Color(0xFF18191C), onSurface = Color(0xFFF1F1EE),
        surfaceVariant = Color(0xFF1F2024), onSurfaceVariant = Color(0xFF9B9BA2),
        surfaceTint = Color.Transparent,
        outline = Color(0xFF33343A), outlineVariant = Color(0xFF26272B),
        error = Color(0xFFF87171), onError = Color(0xFF101113),
        errorContainer = Color(0xFF301616), onErrorContainer = Color(0xFFFCA5A5)
    )
} else {
    lightColorScheme(
        primary = Color(0xFF5B5CE2), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFEDEDFC), onPrimaryContainer = Color(0xFF4646C8),
        secondary = Color(0xFF5B5CE2), onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFEDEDFC), onSecondaryContainer = Color(0xFF4646C8),
        tertiary = Color(0xFF0D9488), onTertiary = Color(0xFFFFFFFF),
        background = Color(0xFFF7F7F4), onBackground = Color(0xFF1B1B18),
        surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1B1B18),
        surfaceVariant = Color(0xFFF1F1ED), onSurfaceVariant = Color(0xFF6E6E67),
        surfaceTint = Color.Transparent,
        outline = Color(0xFFD8D8D1), outlineVariant = Color(0xFFE6E6E0),
        error = Color(0xFFDC2626), onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFDEDED), onErrorContainer = Color(0xFFB91C1C)
    )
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
        appConfig.themeId == "calm" -> calmColorScheme(darkTheme)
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
                    primaryContainer = darkPrimary.copy(alpha = 0.22f),
                    onPrimaryContainer = darkPrimary,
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
                    primaryContainer = lightPrimary.copy(alpha = 0.12f),
                    onPrimaryContainer = lightPrimary,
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
