package io.github.kotaooka.carlog.domain

data class Placed(val left: Float, val top: Float, val width: Float, val height: Float)

data class PhotoPlace(val x: Float = 0.5f, val y: Float = 0.5f, val zoom: Float = 1f) {
    fun on(photoWidth: Int, photoHeight: Int, boxWidth: Float, boxHeight: Float): Placed {
        val width = boxWidth * zoom.coerceIn(1f, MAX_ZOOM)
        val height = width * photoHeight / photoWidth
        return Placed(edge(x, width, boxWidth), edge(y, height, boxHeight), width, height)
    }

    fun moved(dx: Float, dy: Float, factor: Float, photoWidth: Int, photoHeight: Int, boxWidth: Float, boxHeight: Float): PhotoPlace {
        val next = copy(zoom = (zoom * factor).coerceIn(1f, MAX_ZOOM))
        val at = next.on(photoWidth, photoHeight, boxWidth, boxHeight)
        fun center(start: Float, length: Float, box: Float, by: Float) = ((box / 2 - edge((box / 2 - start - by) / length, length, box)) / length)
        return next.copy(x = center(at.left, at.width, boxWidth, dx), y = center(at.top, at.height, boxHeight, dy))
    }

    private fun edge(center: Float, length: Float, box: Float): Float =
        if (length <= box) (box - length) / 2 else (box / 2 - center * length).coerceIn(box - length, 0f)

    companion object {
        const val MAX_ZOOM = 5f
    }
}

data class CarPhoto(val file: String, val place: PhotoPlace)
