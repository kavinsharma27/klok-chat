package com.klokchat.api.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val OledBackground = Color(0xFF0B1220)
val OledSurface = Color(0xFF111A2C)
val OledSurfaceVariant = Color(0xFF18243B)
val AnalyticsCardDark = Color(0xFF141821)
val AnalyticsGreen = Color(0xFF16C47F)
val FreeTierBadgeBg = Color(0xFF103730)
val FreeTierBadgeText = Color(0xFF4BE3A8)
val PaidTierBadgeBg = Color(0xFF3A2810)
val PaidTierBadgeText = Color(0xFFFFC266)
val DangerRed = Color(0xFFFF5C6C)
val DangerBgDark = Color(0xFF3B141C)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF33C9FF),
    onPrimary = Color(0xFF062045),
    secondary = AnalyticsGreen,
    onSecondary = Color(0xFF042217),
    background = OledBackground,
    surface = OledSurface,
    surfaceVariant = OledSurfaceVariant,
    onBackground = Color(0xFFF2F4F8),
    onSurface = Color(0xFFF2F4F8),
    onSurfaceVariant = Color(0xFF93A4C3),
    outline = Color(0xFF263552),
    error = DangerRed
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF4F67F5),
    onPrimary = Color.White,
    secondary = Color(0xFF0F9D68),
    onSecondary = Color.White,
    background = Color(0xFFF4F6FC),
    surface = Color.White,
    surfaceVariant = Color(0xFFEDF1FA),
    onBackground = Color(0xFF141824),
    onSurface = Color(0xFF141824),
    onSurfaceVariant = Color(0xFF5C6882),
    outline = Color(0xFFDCE3F2),
    error = Color(0xFFD93025)
)

val CodeTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 13.sp,
    lineHeight = 19.sp
)

private val AppTypography = Typography(
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.5.sp, lineHeight = 21.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
)

@Composable
fun KlokChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, typography = AppTypography, content = content)
}
