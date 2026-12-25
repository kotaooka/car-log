package io.github.kotaooka.carlog.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import io.github.kotaooka.carlog.domain.CarPhoto
import io.github.kotaooka.carlog.domain.PhotoPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class CarPhotos(private val context: Context, private val settings: Settings) {
    private val dir = folder(context)

    suspend fun read(uri: Uri): Bitmap = decode(ImageDecoder.createSource(context.contentResolver, uri))

    suspend fun load(photo: CarPhoto): Bitmap? = try {
        decode(ImageDecoder.createSource(File(dir, photo.file)))
    } catch (e: IOException) {
        null
    }

    suspend fun save(image: Bitmap, place: PhotoPlace) = withContext(Dispatchers.IO) {
        dir.mkdirs()
        val name = "photo-${System.currentTimeMillis()}"
        val draft = File(dir, "$name.tmp")
        try {
            FileOutputStream(draft).use {
                if (!image.compress(if (image.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, it)) throw IOException("compress")
                it.fd.sync()
            }
            if (!draft.renameTo(File(dir, name))) throw IOException("rename")
        } finally {
            draft.delete()
        }
        if (!settings.setCarPhoto(CarPhoto(name, place))) throw IOException("settings")
        sweep(name)
    }

    suspend fun move(photo: CarPhoto) = withContext(Dispatchers.IO) { if (!settings.setCarPhoto(photo)) throw IOException("settings") }

    suspend fun clear() = withContext(Dispatchers.IO) {
        if (!settings.setCarPhoto(null)) throw IOException("settings")
        sweep(null)
    }

    private fun sweep(keep: String?) {
        dir.listFiles()?.filter { it.name != keep }?.forEach { it.delete() }
    }

    private suspend fun decode(source: ImageDecoder.Source): Bitmap = withContext(Dispatchers.IO) {
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = maxOf(info.size.width, info.size.height)
            if (long > LONG_SIDE) decoder.setTargetSize((info.size.width * LONG_SIDE / long).coerceAtLeast(1), (info.size.height * LONG_SIDE / long).coerceAtLeast(1))
        }
    }

    companion object {
        private const val LONG_SIDE = 2400

        fun folder(context: Context) = File(context.filesDir, "car")
    }
}
