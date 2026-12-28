package com.enternalrev.cyrozen.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.enternalrev.cyrozen.R

val DotoFont = FontFamily(
    Font(R.font.doto_regular, FontWeight.Normal),
    Font(R.font.doto_medium, FontWeight.Medium),
    Font(R.font.doto_bold, FontWeight.Bold),
    Font(R.font.doto_black, FontWeight.Black),
)

val MonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

data class NothingPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val card: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color = Color(0xFFD71921),
    val onAccent: Color = Color.White,
)

val DarkNothingPalette = NothingPalette(
    isDark = true,
    bg = Color(0xFF000000),
    surface = Color(0xFF0C0C0C),
    card = Color(0xFF141414),
    border = Color(0xFF262626),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF8A8A8A),
)

val LightNothingPalette = NothingPalette(
    isDark = false,
    bg = Color(0xFFF5F5F5),
    surface = Color(0xFFFFFFFF),
    card = Color(0xFFEBEBEB),
    border = Color(0xFFD4D4D4),
    textPrimary = Color(0xFF0A0A0A),
    textSecondary = Color(0xFF616161),
)

val LocalNothingColors = staticCompositionLocalOf { DarkNothingPalette }

private val NothingTypography = Typography(
    displaySmall = TextStyle(fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = 1.5.sp),
    headlineMedium = TextStyle(fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 1.2.sp),
    titleMedium = TextStyle(fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 0.8.sp),
    bodyMedium = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    bodySmall = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 15.sp),
    labelMedium = TextStyle(fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp),
    labelSmall = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Medium, fontSize = 10.sp, letterSpacing = 0.6.sp),
)

@Composable
fun CyrozenTheme(
    isDark: Boolean = true,
    content: @Composable () -> Unit,
) {
    val palette = if (isDark) DarkNothingPalette else LightNothingPalette
    val m3Scheme = if (isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.card,
            outline = palette.border,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.card,
            outline = palette.border,
        )
    }

    CompositionLocalProvider(LocalNothingColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = NothingTypography,
            content = content,
        )
    }
}
