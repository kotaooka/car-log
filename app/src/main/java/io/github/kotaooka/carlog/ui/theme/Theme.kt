package io.github.kotaooka.carlog.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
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
import io.github.kotaooka.carlog.domain.CarPaint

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
    val fill: Color,
    val onFill: Color,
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

private val Light = CarColors(
    dark = false,
    bg = Color(0xFFF1F4F7),
    surface = Color(0xFFFFFFFF),
    raised = Color(0xFFFFFFFF),
    edge = Color(0xFFCFD7DF),
    ink = Color(0xFF121A23),
    sub = Color(0xFF4E5B69),
    accent = Color(0xFF1B57CC),
    fill = Color(0xFF1B57CC),
    onFill = Color(0xFFFFFFFF),
    warn = Color(0xFFA84B00),
    track = Color(0xFFD3DBE3),
    lead = Color(0xFF8593A1),
    land = Color(0xFFE5EAEF),
    park = Color(0xFFCFE4D3),
    water = Color(0xFFB9D6EC),
    roadMinor = Color(0xFFF6F8FA),
    roadMajor = Color(0xFFFFFFFF),
    roadCasing = Color(0xFFC6D0DA),
    shadow = Color(0xFF16212E),
    chartFuel = Color(0xFF1B57CC),
    chartMaint = Color(0xFFC2620A),
)

private val Dark = CarColors(
    dark = true,
    bg = Color(0xFF0B1017),
    surface = Color(0xFF151C25),
    raised = Color(0xFF1E2733),
    edge = Color(0xFF364352),
    ink = Color(0xFFEDF2F7),
    sub = Color(0xFFA3B1BF),
    accent = Color(0xFF85ACFF),
    fill = Color(0xFF85ACFF),
    onFill = Color(0xFF07152F),
    warn = Color(0xFFFFB454),
    track = Color(0xFF2C3744),
    lead = Color(0xFF6E7F90),
    land = Color(0xFF111922),
    park = Color(0xFF13261F),
    water = Color(0xFF12293B),
    roadMinor = Color(0xFF1F2A36),
    roadMajor = Color(0xFF33414F),
    roadCasing = Color(0xFF0A0F15),
    shadow = Color(0xFF000000),
    chartFuel = Color(0xFF4F86F7),
    chartMaint = Color(0xFFCF7A22),
)

private class Accent(val light: Long, val dark: Long, val onDark: Long)

private val Brand = Accent(0xFF1B57CC, 0xFF85ACFF, 0xFF07152F)

private fun accentOf(paint: CarPaint) = when (paint) {
    CarPaint.WHITE, CarPaint.SILVER, CarPaint.GRAY, CarPaint.BLACK, CarPaint.BLUE -> Brand
    CarPaint.NAVY -> Accent(0xFF2A4596, 0xFFA3B5F7, 0xFF0B1433)
    CarPaint.GREEN -> Accent(0xFF0E6B46, 0xFF62CF9B, 0xFF04200F)
    CarPaint.BROWN -> Accent(0xFF7D4A29, 0xFFE0AC86, 0xFF2A1406)
    CarPaint.RED -> Accent(0xFFB4162B, 0xFFFF736E, 0xFF34040A)
    CarPaint.YELLOW -> Accent(0xFF745600, 0xFFF4CE52, 0xFF261B00)
}

fun carColors(dark: Boolean, paint: CarPaint): CarColors {
    val a = accentOf(paint)
    return when {
        dark -> Dark.copy(accent = Color(a.dark), fill = Color(a.dark), onFill = Color(a.onDark))
        paint == CarPaint.YELLOW -> Light.copy(accent = Color(a.light), fill = Color(0xFFF5C426), onFill = Color(0xFF241A00))
        else -> Light.copy(accent = Color(a.light), fill = Color(a.light))
    }
}

val LocalCarColors = compositionLocalOf { Light }

val LocalCarPaint = staticCompositionLocalOf { CarPaint.DEFAULT }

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
fun CarLogTheme(paint: CarPaint = CarPaint.DEFAULT, dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val still = carColors(dark, paint)
    val accent by animateColorAsState(still.accent, tween(450), label = "accent")
    val fill by animateColorAsState(still.fill, tween(450), label = "fill")
    val onFill by animateColorAsState(still.onFill, tween(450), label = "onFill")
    val c = still.copy(accent = accent, fill = fill, onFill = onFill)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = c.accent, onPrimary = if (dark) c.onFill else c.surface, primaryContainer = c.fill, onPrimaryContainer = c.onFill,
        secondary = c.ink, onSecondary = c.bg, secondaryContainer = c.track, onSecondaryContainer = c.ink,
        tertiary = c.chartMaint, background = c.bg, onBackground = c.ink,
        surface = c.surface, onSurface = c.ink, surfaceVariant = c.raised, onSurfaceVariant = c.sub, surfaceTint = c.surface,
        error = c.warn, outline = c.lead, outlineVariant = c.track,
        inverseSurface = c.ink, inverseOnSurface = c.bg, inversePrimary = carColors(!dark, paint).accent,
        surfaceContainerLowest = c.bg, surfaceContainerLow = c.surface, surfaceContainer = c.surface,
        surfaceContainerHigh = c.surface, surfaceContainerHighest = c.raised,
    )
    CompositionLocalProvider(LocalCarColors provides c, LocalCarPaint provides paint) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
