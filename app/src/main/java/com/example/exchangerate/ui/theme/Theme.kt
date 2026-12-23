package com.example.exchangerate.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

private val TealPrimaryLight = Color(0xFF0F4C5C)
private val TealOnPrimaryLight = Color(0xFFFFFFFF)
private val TealContainerLight = Color(0xFFD2ECEE)
private val TealOnContainerLight = Color(0xFF062932)

private val MintSecondaryLight = Color(0xFF1F7A6E)
private val MintContainerLight = Color(0xFFD4F0EA)
private val MintOnContainerLight = Color(0xFF082E29)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = TealOnPrimaryLight,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = TealOnContainerLight,
    secondary = MintSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = MintContainerLight,
    onSecondaryContainer = MintOnContainerLight,
    background = Color(0xFFF3F6F7),
    onBackground = Color(0xFF121C1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF121C1F),
    surfaceVariant = Color(0xFFE9EFF1),
    onSurfaceVariant = Color(0xFF4D5E63),
    outline = Color(0xFFD0DBE0),
    outlineVariant = Color(0xFFE3EBEE),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFFCEEEE),
    onErrorContainer = Color(0xFF601410),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF7FD1DF),
    onPrimary = Color(0xFF003640),
    primaryContainer = Color(0xFF144E5D),
    onPrimaryContainer = Color(0xFFC7EEF5),
    secondary = Color(0xFF7AD6C4),
    onSecondary = Color(0xFF003730),
    secondaryContainer = Color(0xFF124F46),
    onSecondaryContainer = Color(0xFFBCEFE4),
    background = Color(0xFF0D1417),
    onBackground = Color(0xFFE5EEF0),
    surface = Color(0xFF162024),
    onSurface = Color(0xFFE5EEF0),
    surfaceVariant = Color(0xFF202E33),
    onSurfaceVariant = Color(0xFFA0B3B8),
    outline = Color(0xFF31444A),
    outlineVariant = Color(0xFF233238),
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF5A1D1B),
    onErrorContainer = Color(0xFFF9DEDC),
)

val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun ExchangeRateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content,
    )
}
