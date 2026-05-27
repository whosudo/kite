package com.example.myapp.ui.theme

import android.app.Activity
import android.graphics.Color
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.myapp.AppConfig
import com.example.myapp.themePresets

private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

@Composable
fun MyAppTheme(
    appConfig: AppConfig = AppConfig(),
    content: @Composable () -> Unit
) {
    val darkTheme = appConfig.isDarkMode

    val colorScheme = when {
        appConfig.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> {
            val preset = themePresets.find { it.id == appConfig.themeId }
            val primaryInt = try { Color.parseColor(preset?.lightPrimary ?: "#6650A4") } catch (_: Exception) { 0xFF6650A4.toInt() }
            val darkPrimaryInt = try { Color.parseColor(preset?.darkPrimary ?: "#B388FF") } catch (_: Exception) { 0xFFB388FF.toInt() }
            if (darkTheme) {
                darkColorScheme(
                    primary = androidx.compose.ui.graphics.Color(darkPrimaryInt)
                )
            } else {
                lightColorScheme(
                    primary = androidx.compose.ui.graphics.Color(primaryInt)
                )
            }
        }
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val customBarColor = if (appConfig.statusBarColor.isNotEmpty()) {
                try { Color.parseColor(appConfig.statusBarColor) } catch (_: Exception) { Color.TRANSPARENT }
            } else Color.TRANSPARENT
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