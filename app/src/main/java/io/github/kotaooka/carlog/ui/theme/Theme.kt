package io.github.kotaooka.carlog.ui.theme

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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.kotaooka.carlog.R

@Immutable
data class CarColors(
    val bg: Color,
    val dial: Color,
    val ink: Color,
    val needle: Color,
    val onNeedle: Color,
    val warn: Color,
    val sub: Color,
    val track: Color,
    val win: Color,
    val seg: Color,
    val chartFuel: Color,
    val chartMaint: Color,
)

val LightCarColors = CarColors(
    bg = Color(0xFFE9EDF1),
    dial = Color(0xFFFFFFFF),
    ink = Color(0xFF1E2A36),
    needle = Color(0xFFE07A00),
    onNeedle = Color(0xFF16120A),
    warn = Color(0xFFD33A2C),
    sub = Color(0xFF5F6C7A),
    track = Color(0xFFD5DCE3),
    win = Color(0xFF1B2421),
    seg = Color(0xFF9BE15D),
    chartFuel = Color(0xFFE07A00),
    chartMaint = Color(0xFF3B78C2),
)

val DarkCarColors = CarColors(
    bg = Color(0xFF0E1822),
    dial = Color(0xFF172433),
    ink = Color(0xFFE6EDF3),
    needle = Color(0xFFFF9A1F),
    onNeedle = Color(0xFF16120A),
    warn = Color(0xFFFF5A4A),
    sub = Color(0xFF8C9AA8),
    track = Color(0xFF26374A),
    win = Color(0xFF050807),
    seg = Color(0xFFA8F070),
    chartFuel = Color(0xFFD9790A),
    chartMaint = Color(0xFF4C86CC),
)

val LocalCarColors = staticCompositionLocalOf { LightCarColors }

val NumFont = FontFamily(Font(R.font.chakra_petch_semibold, FontWeight.SemiBold))
val SegFont = FontFamily(Font(R.font.dseg7_classic_bold, FontWeight.Bold))

object CarTheme {
    val colors: CarColors
        @Composable get() = LocalCarColors.current
}

fun numStyle(size: Int) = TextStyle(
    fontFamily = NumFont,
    fontWeight = FontWeight.SemiBold,
    fontSize = size.sp,
    fontFeatureSettings = "tnum",
)

fun segStyle(size: Int) = TextStyle(
    fontFamily = SegFont,
    fontWeight = FontWeight.Bold,
    fontSize = size.sp,
)

@Composable
fun CarLogTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkCarColors else LightCarColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.needle, onPrimary = c.onNeedle, background = c.bg, onBackground = c.ink,
            surface = c.dial, onSurface = c.ink, surfaceVariant = c.track, onSurfaceVariant = c.sub,
            error = c.warn, outline = c.sub, surfaceContainer = c.dial, surfaceContainerHigh = c.dial,
            surfaceContainerHighest = c.track,
        )
    } else {
        lightColorScheme(
            primary = c.needle, onPrimary = c.onNeedle, background = c.bg, onBackground = c.ink,
            surface = c.dial, onSurface = c.ink, surfaceVariant = c.track, onSurfaceVariant = c.sub,
            error = c.warn, outline = c.sub, surfaceContainer = c.dial, surfaceContainerHigh = c.dial,
            surfaceContainerHighest = c.track,
        )
    }
    val base = Typography()
    val typography = Typography(
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
        bodyLarge = base.bodyLarge.copy(fontSize = 16.sp),
        bodyMedium = base.bodyMedium.copy(fontSize = 14.sp),
        labelMedium = base.labelMedium.copy(fontSize = 12.sp),
    )
    CompositionLocalProvider(LocalCarColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
