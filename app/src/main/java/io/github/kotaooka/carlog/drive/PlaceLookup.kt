package io.github.kotaooka.carlog.drive

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import io.github.kotaooka.carlog.domain.drive.PlaceName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume

class PlaceLookup(private val context: Context) {
    suspend fun find(lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        val found = withTimeoutOrNull(TIMEOUT_MS) { addresses(lat, lon) } ?: return null
        val a = found.firstOrNull() ?: return ""
        return PlaceName.of(a.locality ?: a.subAdminArea, a.subLocality, a.thoroughfare) ?: ""
    }

    private suspend fun addresses(lat: Double, lon: Double): List<Address>? {
        val geocoder = Geocoder(context, Locale.JAPAN)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return suspendCancellableCoroutine { waiting ->
                geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: List<Address>) = waiting.resume(addresses)
                    override fun onError(errorMessage: String?) = waiting.resume(null)
                })
            }
        }
        return withContext(Dispatchers.IO) {
            try {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 1)
            } catch (e: IOException) {
                null
            }
        }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000L
    }
}
