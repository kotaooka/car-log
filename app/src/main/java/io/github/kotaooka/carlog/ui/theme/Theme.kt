package io.github.kotaooka.carlog.ui.theme

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.kotaooka.carlog.R

@Immutable
data class CarColors(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val raised: Color,
    val edge: Color,
    val ink: Color,
    val sub: Color,
    val accent: Color,
    val onAccent: Color,
    val warn: Color,
    val track: Color,
    val lead: Color,
    val land: Color,
    val park: Color,
    val water: Color,
    val roadMinor: Color,
    val roadMajor: Color,
    val roadCasing: Color,
    val shadow: Color,
    val chartFuel: Color,
    val chartMaint: Color,
)

val LightCarColors = CarColors(
    dark = false,
    bg = Color(0xFFEEF1F0),
    surface = Color(0xFFFAFCFB),
    raised = Color(0xFFFCFDFD),
    edge = Color(0xFFC3CCCB),
    ink = Color(0xFF1C2426),
    sub = Color(0xFF4C5A5D),
    accent = Color(0xFFA8481F),
    onAccent = Color(0xFFFFFFFF),
    warn = Color(0xFFB85C00),
    track = Color(0xFFBAC4C3),
    lead = Color(0xFF7F8D8F),
    land = Color(0xFFDFE6E4),
    park = Color(0xFFCBDACD),
    water = Color(0xFFBFD3D6),
    roadMinor = Color(0xFFF0F4F3),
    roadMajor = Color(0xFFFFFFFF),
    roadCasing = Color(0xFFC3CDCB),
    shadow = Color(0xFF1C2426),
    chartFuel = Color(0xFFA8481F),
    chartMaint = Color(0xFF0A78A0),
)

val DarkCarColors = CarColors(
    dark = true,
    bg = Color(0xFF162024),
    surface = Color(0xFF1E2B31),
    raised = Color(0xFF26343A),
    edge = Color(0xFF4A5E66),
    ink = Color(0xFFEAF0EF),
    sub = Color(0xFFA9B8BB),
    accent = Color(0xFFF0925F),
    onAccent = Color(0xFF23120A),
    warn = Color(0xFFFFB454),
    track = Color(0xFF40525A),
    lead = Color(0xFF7C8F95),
    land = Color(0xFF1C2A30),
    park = Color(0xFF1D322F),
    water = Color(0xFF1C3A44),
    roadMinor = Color(0xFF293A41),
    roadMajor = Color(0xFF3B4F57),
    roadCasing = Color(0xFF152126),
    shadow = Color(0xFF04080A),
    chartFuel = Color(0xFFD9783F),
    chartMaint = Color(0xFF2E9DBB),
)

val LocalCarColors = staticCompositionLocalOf { LightCarColors }

val TextFont = FontFamily(Font(R.font.mplus1p_medium, FontWeight.Medium), Font(R.font.mplus1p_bold, FontWeight.Bold))

@OptIn(ExperimentalTextApi::class)
private fun overpass(weight: FontWeight) =
    Font(R.font.overpass, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val NumFont = FontFamily(overpass(FontWeight.SemiBold), overpass(FontWeight.Bold))

object CarTheme {
    val colors: CarColors
        @Composable get() = LocalCarColors.current
}

fun numStyle(size: Int, weight: FontWeight = FontWeight.SemiBold) = TextStyle(
    fontFamily = NumFont,
    fontWeight = weight,
    fontSize = size.sp,
    letterSpacing = if (size >= 40) (-0.025).em else 0.em,
    fontFeatureSettings = "tnum",
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

fun textStyle(size: Int, weight: FontWeight = FontWeight.Medium, line: Float = 1.45f) = TextStyle(
    fontFamily = TextFont,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * line).sp,
    letterSpacing = 0.em,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

@Composable
fun TextStyle.capped(max: Float): TextStyle {
    val k = minOf(1f, max / LocalDensity.current.fontScale)
    return copy(fontSize = fontSize * k, lineHeight = if (lineHeight.isSp) lineHeight * k else lineHeight)
}

private val typography = Typography(
    displayLarge = textStyle(40, FontWeight.Bold),
    displayMedium = textStyle(34, FontWeight.Bold),
    displaySmall = textStyle(28, FontWeight.Bold),
    headlineLarge = textStyle(26, FontWeight.Bold),
    headlineMedium = textStyle(24, FontWeight.Bold),
    headlineSmall = textStyle(22, FontWeight.Bold),
    titleLarge = textStyle(20, FontWeight.Bold),
    titleMedium = textStyle(16, FontWeight.Bold),
    titleSmall = textStyle(14, FontWeight.Bold),
    bodyLarge = textStyle(16),
    bodyMedium = textStyle(14, line = 1.6f),
    bodySmall = textStyle(12, line = 1.6f),
    labelLarge = textStyle(14, FontWeight.Bold),
    labelMedium = textStyle(13),
    labelSmall = textStyle(12),
)

@Composable
fun CarLogTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkCarColors else LightCarColors
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accent, onPrimaryContainer = c.onAccent,
        secondary = c.ink, onSecondary = c.bg, secondaryContainer = c.track, onSecondaryContainer = c.ink,
        tertiary = c.chartMaint, background = c.bg, onBackground = c.ink,
        surface = c.surface, onSurface = c.ink, surfaceVariant = c.raised, onSurfaceVariant = c.sub, surfaceTint = c.surface,
        error = c.warn, outline = c.lead, outlineVariant = c.track,
        inverseSurface = c.ink, inverseOnSurface = c.bg, inversePrimary = if (dark) LightCarColors.accent else DarkCarColors.accent,
        surfaceContainerLowest = c.bg, surfaceContainerLow = c.surface, surfaceContainer = c.surface,
        surfaceContainerHigh = c.surface, surfaceContainerHighest = c.raised,
    )
    CompositionLocalProvider(LocalCarColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
