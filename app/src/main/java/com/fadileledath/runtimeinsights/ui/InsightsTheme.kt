package com.fadileledath.runtimeinsights.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF176B5B), onPrimary = Color.White,
    primaryContainer = Color(0xFFD8EEE5), onPrimaryContainer = Color(0xFF123E34),
    secondary = Color(0xFF74613C), secondaryContainer = Color(0xFFF2E8CF),
    background = Color(0xFFF6F7F2), onBackground = Color(0xFF202B27),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF202B27),
    surfaceVariant = Color(0xFFE9EEE7), onSurfaceVariant = Color(0xFF58655E),
    outlineVariant = Color(0xFFDCE3DA),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF98D5BD), onPrimary = Color(0xFF07382B),
    primaryContainer = Color(0xFF1B4E3F), onPrimaryContainer = Color(0xFFD8EEE5),
    secondary = Color(0xFFDAC698), secondaryContainer = Color(0xFF51452A),
    background = Color(0xFF101915), onBackground = Color(0xFFE0EAE2),
    surface = Color(0xFF19231E), onSurface = Color(0xFFE0EAE2),
    surfaceVariant = Color(0xFF27362D), onSurfaceVariant = Color(0xFFADBDB1),
    outlineVariant = Color(0xFF38473E),
)
private val InsightsTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.8).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 34.sp, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 23.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
)
@Composable
fun InsightsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, typography = InsightsTypography, content = content)
}
