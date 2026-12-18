package io.github.kotaooka.carlog.domain.drive

data class NamedPlace(val id: Long, val name: String, val lat: Double, val lon: Double)

object PlaceName {
    const val NEAR_M = 150.0
    private val block = Regex("[一二三四五六七八九十]+丁目.*$|[0-9０-９].*$|(無)?番地.*$")

    fun of(locality: String?, subLocality: String?, thoroughfare: String?): String? {
        val parts = mutableListOf<String>()
        for (raw in listOf(locality, subLocality, thoroughfare)) {
            val name = raw?.trim()?.replace(block, "")?.trim().orEmpty()
            if (name.isNotEmpty() && parts.none { it.endsWith(name) }) parts += name
        }
        return parts.joinToString("").ifEmpty { null }
    }

    fun near(lat: Double, lon: Double, places: List<NamedPlace>): NamedPlace? =
        places.map { it to metersBetween(lat, lon, it.lat, it.lon) }
            .filter { it.second <= NEAR_M }
            .minByOrNull { it.second }?.first
}
