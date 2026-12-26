package com.iqbal.seatwatcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** Paper ticket palette: white tickets on pale green. The look is the same in light and dark mode. */
object TicketColors {
    val Ground = Color(0xFFBFDCCB)
    val Paper = Color(0xFFF6FBF7)
    val Ink = Color(0xFF10301F)
    val Green = Color(0xFF0B5A3C)
    val Perforation = Color(0xFF9CC3AD)
    val Stub = Color(0xFF5F9378)
    val Stamp = Color(0xFFB3202C)
    val SoldOut = Color(0xFF4A6656)
}

/** Fonts that ship with Android, so nothing is downloaded. Missing ones fall back to the default. */
object TicketFonts {
    val Condensed = FontFamily(
        Font(DeviceFontFamilyName("sans-serif-condensed"), weight = FontWeight.Normal),
        Font(DeviceFontFamilyName("sans-serif-condensed"), weight = FontWeight.Bold),
    )
    val Typewriter = FontFamily(Font(DeviceFontFamilyName("serif-monospace")))
}

/** Semantic colors, readable on both the ground and the ticket paper. */
@Immutable
data class StatusColors(val good: Color, val bad: Color, val warn: Color, val muted: Color)

private val Status = StatusColors(
    good = TicketColors.Green, bad = Color(0xFF9E1B26), warn = Color(0xFF8A3B00), muted = Color(0xFF3A5546),
)

val LocalStatusColors = staticCompositionLocalOf { Status }

private val Scheme = lightColorScheme(
    primary = TicketColors.Green, onPrimary = Color.White,
    primaryContainer = Color(0xFFA9D3BA), onPrimaryContainer = TicketColors.Ink,
    secondary = Color(0xFF3A5546), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEEE3), onSecondaryContainer = TicketColors.Ink,
    tertiary = Color(0xFF3B6470), onTertiary = Color.White,
    background = TicketColors.Ground, onBackground = TicketColors.Ink,
    surface = TicketColors.Ground, onSurface = TicketColors.Ink,
    surfaceVariant = Color(0xFFDCEEE3), onSurfaceVariant = Color(0xFF2F4C3C),
    surfaceTint = TicketColors.Green,
    surfaceContainerLowest = TicketColors.Paper, surfaceContainerLow = TicketColors.Paper,
    surfaceContainer = TicketColors.Paper, surfaceContainerHigh = TicketColors.Paper,
    surfaceContainerHighest = Color(0xFFDCEEE3),
    outline = Color(0xFF45705A), outlineVariant = TicketColors.Perforation,
    error = Color(0xFF9E1B26), onError = Color.White,
    inverseSurface = TicketColors.Ink, inverseOnSurface = TicketColors.Paper, inversePrimary = Color(0xFF8BD6A6),
)

private val Type = Typography().run {
    copy(
        titleLarge = titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        titleSmall = titleSmall.copy(fontWeight = FontWeight.Bold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.Bold),
    )
}

@Composable
fun SeatWatcherTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStatusColors provides Status) {
        MaterialTheme(colorScheme = Scheme, typography = Type, content = content)
    }
}
