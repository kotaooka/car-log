package io.github.kotaooka.carlog.ui.car

import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.CarPaint
import io.github.kotaooka.carlog.domain.PaintMix
import io.github.kotaooka.carlog.ui.theme.LocalCarPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.IntBuffer
import java.util.concurrent.atomic.AtomicInteger

class CarShots(val base: IntArray, val glow: IntArray)

val CAR_TURN = CarShots(
    intArrayOf(R.drawable.car_turn_00, R.drawable.car_turn_01, R.drawable.car_turn_02, R.drawable.car_turn_03, R.drawable.car_turn_04, R.drawable.car_turn_05, R.drawable.car_turn_06, R.drawable.car_turn_07, R.drawable.car_turn_08, R.drawable.car_turn_09, R.drawable.car_turn_10, R.drawable.car_turn_11, R.drawable.car_turn_12, R.drawable.car_turn_13, R.drawable.car_turn_14, R.drawable.car_turn_15, R.drawable.car_turn_16, R.drawable.car_turn_17, R.drawable.car_turn_18, R.drawable.car_turn_19, R.drawable.car_turn_20, R.drawable.car_turn_21, R.drawable.car_turn_22, R.drawable.car_turn_23),
    intArrayOf(R.drawable.glow_car_turn_00, R.drawable.glow_car_turn_01, R.drawable.glow_car_turn_02, R.drawable.glow_car_turn_03, R.drawable.glow_car_turn_04, R.drawable.glow_car_turn_05, R.drawable.glow_car_turn_06, R.drawable.glow_car_turn_07, R.drawable.glow_car_turn_08, R.drawable.glow_car_turn_09, R.drawable.glow_car_turn_10, R.drawable.glow_car_turn_11, R.drawable.glow_car_turn_12, R.drawable.glow_car_turn_13, R.drawable.glow_car_turn_14, R.drawable.glow_car_turn_15, R.drawable.glow_car_turn_16, R.drawable.glow_car_turn_17, R.drawable.glow_car_turn_18, R.drawable.glow_car_turn_19, R.drawable.glow_car_turn_20, R.drawable.glow_car_turn_21, R.drawable.glow_car_turn_22, R.drawable.glow_car_turn_23),
)
val ENGINE_OPEN = CarShots(
    intArrayOf(R.drawable.part_engine_0, R.drawable.part_engine_1, R.drawable.part_engine_2, R.drawable.part_engine_3, R.drawable.part_engine_4, R.drawable.part_engine_5, R.drawable.part_engine_6, R.drawable.part_engine_7, R.drawable.part_engine_8, R.drawable.part_engine_9),
    intArrayOf(R.drawable.glow_part_engine_0, R.drawable.glow_part_engine_1, R.drawable.glow_part_engine_2, R.drawable.glow_part_engine_3, R.drawable.glow_part_engine_4, R.drawable.glow_part_engine_5, R.drawable.glow_part_engine_6, R.drawable.glow_part_engine_7, R.drawable.glow_part_engine_8, R.drawable.glow_part_engine_9),
)
val CAR_TOP = CarShots(intArrayOf(R.drawable.car_top), intArrayOf(R.drawable.glow_car_top))
val CAR_FIRST = CarShots(intArrayOf(R.drawable.car_turn_00), intArrayOf(R.drawable.glow_car_turn_00))

const val CAR_FRAME_M = 5.3f
const val CAR_TARGET_M = 0.55f
const val CAR_FROM_EL = 12f
const val CAR_TO_EL = 90f
const val CAR_NOSE = 142.0

private const val WORKERS = 3
private const val KEPT = 4

private data class Key(val id: Int, val paint: CarPaint, val dark: Boolean)

private object Recent {
    private val kept = LinkedHashMap<Key, ImageBitmap>(8, 0.75f, true)

    @Synchronized
    fun get(key: Key): ImageBitmap? = kept[key]

    @Synchronized
    fun put(key: Key, image: ImageBitmap) {
        kept[key] = image
        while (kept.size > KEPT) kept.remove(kept.keys.first())
    }
}

@Stable
class Frames(private val shots: CarShots, private val paint: CarPaint, private val dark: Boolean) {
    private val loaded = mutableStateMapOf<Int, ImageBitmap>()

    operator fun get(index: Int): ImageBitmap? {
        val i = index.coerceIn(0, shots.base.lastIndex)
        return loaded[i] ?: loaded.entries.minByOrNull { kotlin.math.abs(it.key - i) }?.value
    }

    val count: Int get() = shots.base.size

    fun loadNow(resources: Resources, index: Int, wait: Boolean) {
        val ready = if (wait) recent(resources, shots, index, paint, dark) else Recent.get(Key(shots.base[index], paint, dark))
        if (ready != null) loaded[index] = ready
    }

    suspend fun loadAll(resources: Resources) = coroutineScope {
        val next = AtomicInteger(0)
        repeat(WORKERS) {
            launch {
                while (true) {
                    val i = next.getAndIncrement()
                    if (i >= shots.base.size) break
                    if (i !in loaded) loaded[i] = withContext(Dispatchers.Default) { if (i == 0) recent(resources, shots, 0, paint, dark) else paintCar(resources, shots, i, paint, dark) }
                }
            }
        }
    }
}

private fun pixels(resources: Resources, id: Int): Pair<Bitmap, IntArray> {
    val bitmap = BitmapFactory.decodeResource(
        resources, id,
        BitmapFactory.Options().apply {
            inScaled = false
            inMutable = true
        },
    )
    val out = IntArray(bitmap.width * bitmap.height)
    bitmap.copyPixelsToBuffer(IntBuffer.wrap(out))
    return bitmap to out
}

private fun paintCar(resources: Resources, shots: CarShots, index: Int, paint: CarPaint, dark: Boolean): ImageBitmap {
    val (bitmap, base) = pixels(resources, shots.base[index])
    val (light, glow) = pixels(resources, shots.glow[index])
    light.recycle()
    PaintMix.blend(base, glow, if (dark) paint.dark else paint.light)
    bitmap.copyPixelsFromBuffer(IntBuffer.wrap(base))
    val image = bitmap.copy(Bitmap.Config.HARDWARE, false) ?: bitmap
    if (image !== bitmap) bitmap.recycle()
    return image.asImageBitmap()
}

private fun recent(resources: Resources, shots: CarShots, index: Int, paint: CarPaint, dark: Boolean): ImageBitmap {
    val key = Key(shots.base[index], paint, dark)
    return Recent.get(key) ?: paintCar(resources, shots, index, paint, dark).also { Recent.put(key, it) }
}

fun firstCar(resources: Resources, paint: CarPaint, dark: Boolean): ImageBitmap = recent(resources, CAR_FIRST, 0, paint, dark)

suspend fun loadCar(resources: Resources, paint: CarPaint, dark: Boolean): ImageBitmap = withContext(Dispatchers.Default) { firstCar(resources, paint, dark) }

@Composable
fun rememberFrames(shots: CarShots, first: Int = 0, wait: Boolean = false, next: List<CarShots> = emptyList(), paint: CarPaint = LocalCarPaint.current): Frames {
    val resources = LocalResources.current
    val dark = LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    val frames = remember(shots, paint, dark) { Frames(shots, paint, dark).also { it.loadNow(resources, first, wait) } }
    LaunchedEffect(frames) {
        frames.loadAll(resources)
        withContext(Dispatchers.Default) { next.forEach { recent(resources, it, 0, paint, dark) } }
    }
    return frames
}
