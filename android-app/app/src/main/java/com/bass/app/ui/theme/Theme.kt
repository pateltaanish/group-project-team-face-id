package com.bass.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** BASS palette: near-black forest green with a lime/mint accent. */
object BassColors {
    val Background = Color(0xFF050C08)
    val Surface = Color(0xFF0E1B14)
    val SurfaceHigh = Color(0xFF12241A)
    val Line = Color(0x14BEFFAA)
    val Text = Color(0xFFEAF6EC)
    val Muted = Color(0xFF8EA596)
    val Dim = Color(0xFF5D7364)
    val Lime = Color(0xFFB8F36B)
    val LimeSoft = Color(0xFF7FE08A)
    val Mint = Color(0xFF5FD6A0)
    val OnLime = Color(0xFF0A1A0E)
    val Red = Color(0xFFFF7B7B)
    val Amber = Color(0xFFF5C76B)
    val HeroStart = Color(0xFFD6FF8F)
    val HeroMid = Color(0xFF9DEB72)
}

private val BassDarkColors = darkColorScheme(
    primary = BassColors.Lime,
    onPrimary = BassColors.OnLime,
    primaryContainer = Color(0xFF1F3A1C),
    onPrimaryContainer = BassColors.Lime,
    secondary = BassColors.Mint,
    onSecondary = BassColors.OnLime,
    secondaryContainer = Color(0xFF14352A),
    onSecondaryContainer = BassColors.Mint,
    tertiary = BassColors.LimeSoft,
    background = BassColors.Background,
    onBackground = BassColors.Text,
    surface = BassColors.Surface,
    onSurface = BassColors.Text,
    surfaceVariant = BassColors.SurfaceHigh,
    onSurfaceVariant = BassColors.Muted,
    surfaceContainerLowest = BassColors.Background,
    surfaceContainerLow = BassColors.Surface,
    surfaceContainer = BassColors.Surface,
    surfaceContainerHigh = BassColors.SurfaceHigh,
    surfaceContainerHighest = Color(0xFF183022),
    outline = Color(0xFF2C4434),
    outlineVariant = Color(0xFF1C2E22),
    error = BassColors.Red,
    onError = Color(0xFF3A0B0B),
)

private val Base = Typography()

private val BassTypography = Typography(
    displaySmall = Base.displaySmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp),
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.Bold),
    titleSmall = Base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge,
    bodyMedium = Base.bodyMedium,
    bodySmall = Base.bodySmall,
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp),
    labelMedium = Base.labelMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = Base.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
)

/** Small uppercase caption used above values ("VEHICLE STATUS", "BATTERY"). */
val CaptionStyle = TextStyle(
    fontSize = 11.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = 1.2.sp,
)

private val BassShapes = Shapes(
    extraSmall = RoundedCornerShape(14.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun BassTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BassDarkColors,
        typography = BassTypography,
        shapes = BassShapes,
        content = content,
    )
}
