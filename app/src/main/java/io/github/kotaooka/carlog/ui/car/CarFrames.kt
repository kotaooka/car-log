package io.github.kotaooka.carlog.ui.car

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val CAR_TURN = intArrayOf(R.drawable.car_turn_00, R.drawable.car_turn_01, R.drawable.car_turn_02, R.drawable.car_turn_03, R.drawable.car_turn_04, R.drawable.car_turn_05, R.drawable.car_turn_06, R.drawable.car_turn_07, R.drawable.car_turn_08, R.drawable.car_turn_09, R.drawable.car_turn_10, R.drawable.car_turn_11, R.drawable.car_turn_12, R.drawable.car_turn_13, R.drawable.car_turn_14, R.drawable.car_turn_15, R.drawable.car_turn_16, R.drawable.car_turn_17, R.drawable.car_turn_18, R.drawable.car_turn_19, R.drawable.car_turn_20, R.drawable.car_turn_21, R.drawable.car_turn_22, R.drawable.car_turn_23)
val ENGINE_OPEN = intArrayOf(R.drawable.part_engine_0, R.drawable.part_engine_1, R.drawable.part_engine_2, R.drawable.part_engine_3, R.drawable.part_engine_4, R.drawable.part_engine_5, R.drawable.part_engine_6, R.drawable.part_engine_7, R.drawable.part_engine_8, R.drawable.part_engine_9)

const val CAR_FRAME_M = 5.3f
const val CAR_TARGET_M = 0.55f
const val CAR_FROM_EL = 12f
const val CAR_TO_EL = 90f
const val CAR_NOSE = 142.0

@Stable
class Frames(private val ids: IntArray) {
    private val loaded = mutableStateMapOf<Int, ImageBitmap>()

    operator fun get(index: Int): ImageBitmap? {
        val i = index.coerceIn(0, ids.lastIndex)
        return loaded[i] ?: loaded.entries.minByOrNull { kotlin.math.abs(it.key - i) }?.value
    }

    val count: Int get() = ids.size

    fun loadNow(resources: Resources, index: Int) {
        if (index !in loaded) loaded[index] = decode(resources, ids[index])
    }

    suspend fun loadAll(resources: Resources) {
        for (i in ids.indices) if (i !in loaded) loaded[i] = withContext(Dispatchers.IO) { decode(resources, ids[i]) }
    }
}

private fun decode(resources: Resources, id: Int): ImageBitmap = BitmapFactory.decodeResource(
    resources, id,
    BitmapFactory.Options().apply {
        inScaled = false
        inPreferredConfig = Bitmap.Config.HARDWARE
    },
).asImageBitmap()

@Composable
fun rememberFrames(ids: IntArray, first: Int = 0): Frames {
    val resources = LocalResources.current
    val night = LocalConfiguration.current.uiMode
    val frames = remember(ids, night) { Frames(ids).also { it.loadNow(resources, first) } }
    LaunchedEffect(frames) { frames.loadAll(resources) }
    return frames
}
