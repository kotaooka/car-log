package io.github.kotaooka.carlog.ui.care

import android.content.res.Resources
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.PartArt
import io.github.kotaooka.carlog.ui.theme.CarColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val PartArt.image: Int
    get() = when (this) {
        PartArt.TIRE -> R.drawable.part_tire
        PartArt.PRESSURE -> R.drawable.part_pressure
        PartArt.BRAKE -> R.drawable.part_brake
        PartArt.BRAKE_FLUID -> R.drawable.part_brakefluid
        PartArt.BATTERY -> R.drawable.part_battery
        PartArt.WIPER -> R.drawable.part_wiper
        PartArt.WASHER -> R.drawable.part_washer
        PartArt.CABIN_FILTER -> R.drawable.part_cabinfilter
        PartArt.AIR_FILTER -> R.drawable.part_airfilter
        PartArt.OIL_FILTER -> R.drawable.part_oilfilter
        PartArt.OIL -> R.drawable.part_oil
        PartArt.COOLANT -> R.drawable.part_coolant
        PartArt.PLUG -> R.drawable.part_plug
        PartArt.BELT -> R.drawable.part_belt
        PartArt.TOOL -> R.drawable.part_tool
    }

private suspend fun load(resources: Resources, art: PartArt): ImageBitmap = withContext(Dispatchers.Default) { ImageBitmap.imageResource(resources, art.image) }

@Composable
fun PartPicture(art: PartArt, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    val image by produceState<ImageBitmap?>(null, art) { value = load(resources, art) }
    Crossfade(image, modifier.clearAndSetSemantics { }, tween(240), label = "part") { shown ->
        if (shown != null) Image(shown, contentDescription = null, modifier = Modifier.fillMaxSize())
    }
}

private fun line(data: String) = PathParser().parsePathString(data).toPath()

class CarLine {
    private val body = line("M100 12c34 0 62 10 70 34 6 20 6 44 6 72l2 190c0 34-2 66-8 84-8 20-36 26-70 26s-62-6-70-26c-6-18-8-50-8-84l2-190c0-28 0-52 6-72C38 22 66 12 100 12z")
    private val glass = line("M36 140c18-12 40-18 64-18s46 6 64 18l-14 48c-14-6-32-9-50-9s-36 3-50 9zM50 330c14 6 32 9 50 9s36-3 50-9l12 34c-18 8-38 12-62 12s-44-4-62-12z")
    private val mirrors = line("M24 126l-10 6v12l11-2zM176 126l10 6v12l-11-2z")
    private val lamps = line("M35 44c5-11 13-16 24-18l-5 17zM165 44c-5-11-13-16-24-18l5 17zM31 380l5 18 21 7-5-15zM169 380l-5 18-21 7 5-15z")
    private val seams = line("M33 158l11 40v116l-11 38M167 158l-11 40v116l11 38M27 250h17M156 250h17M60 26c-9 30-14 62-16 92M140 26c9 30 14 62 16 92M52 146l40 18M104 144l40 16")
    private val wheels = listOf(17f to 65f, 173f to 65f, 16f to 305f, 174f to 305f)

    fun draw(scope: DrawScope, c: CarColors) = scope.withTransform({
        scale(SCALE, SCALE, Offset.Zero)
        translate(-100f, -215f)
    }) {
        val ink: Color = c.ink
        wheels.forEach { (x, y) -> drawRoundRect(if (c.dark) c.sub else ink, Offset(x, y), Size(10f, 50f), CornerRadius(4f)) }
        val thick = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thin = Stroke(1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(mirrors, c.track)
        drawPath(mirrors, ink, style = thick)
        drawPath(body, c.surface)
        drawPath(seams, ink, alpha = 0.6f, style = thin)
        drawPath(glass, c.track)
        drawPath(glass, ink, style = thick)
        drawPath(lamps, c.track)
        drawPath(lamps, ink, style = thin)
        drawPath(body, ink, style = thick)
    }

    private companion object {
        const val SCALE = 1.17f
    }
}
