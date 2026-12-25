package io.github.kotaooka.carlog.ui.car

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.CarPaint
import io.github.kotaooka.carlog.domain.PaintMix
import java.nio.IntBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val KEPT = 4

private data class Key(val paint: CarPaint, val dark: Boolean)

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

private fun paintCar(resources: Resources, paint: CarPaint, dark: Boolean): ImageBitmap {
    val (bitmap, base) = pixels(resources, R.drawable.car_turn_00)
    val (light, glow) = pixels(resources, R.drawable.glow_car_turn_00)
    light.recycle()
    PaintMix.blend(base, glow, if (dark) paint.dark else paint.light)
    bitmap.copyPixelsFromBuffer(IntBuffer.wrap(base))
    val image = bitmap.copy(Bitmap.Config.HARDWARE, false) ?: bitmap
    if (image !== bitmap) bitmap.recycle()
    return image.asImageBitmap()
}

fun firstCar(resources: Resources, paint: CarPaint, dark: Boolean): ImageBitmap {
    val key = Key(paint, dark)
    return Recent.get(key) ?: paintCar(resources, paint, dark).also { Recent.put(key, it) }
}

suspend fun loadCar(resources: Resources, paint: CarPaint, dark: Boolean): ImageBitmap = withContext(Dispatchers.Default) { firstCar(resources, paint, dark) }
