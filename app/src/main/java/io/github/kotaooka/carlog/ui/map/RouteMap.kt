package io.github.kotaooka.carlog.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.kotaooka.carlog.domain.drive.Frame
import io.github.kotaooka.carlog.domain.drive.GeoPoint
import io.github.kotaooka.carlog.domain.drive.MapFit
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.textStyle
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import kotlin.math.atan
import kotlin.math.exp

@Composable
fun RouteMap(style: String, points: List<GeoPoint>, frame: Frame, width: Float, height: Float, label: String) {
    val c = CarTheme.colors
    val d = LocalDensity.current.density
    val view = rememberMapView(interactive = true)
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var failed by remember { mutableStateOf(false) }
    DisposableEffect(view) {
        val fail = MapView.OnDidFailLoadingMapListener { failed = true }
        val done = MapView.OnDidFinishRenderingMapListener { if (it) failed = false }
        view.addOnDidFailLoadingMapListener(fail)
        view.addOnDidFinishRenderingMapListener(done)
        view.getMapAsync { map = it }
        onDispose {
            view.removeOnDidFailLoadingMapListener(fail)
            view.removeOnDidFinishRenderingMapListener(done)
        }
    }
    LaunchedEffect(map, style) { map?.setStyle(Style.Builder().fromJson(style)) }
    LaunchedEffect(map, frame, points) {
        val flat = MapFit.fit(points, frame, 0.0, 16.5)
        map?.moveCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(Math.toDegrees(2 * atan(exp(Math.PI * (1 - 2 * flat.centerY))) - Math.PI / 2), flat.centerX * 360 - 180))
                    .zoom(flat.zoom).bearing(0.0).tilt(0.0)
                    .padding(
                        maxOf(0.0, (2 * frame.centerX - width) * d.toDouble()), maxOf(0.0, (2 * frame.centerY - height) * d.toDouble()),
                        maxOf(0.0, (width - 2 * frame.centerX) * d.toDouble()), maxOf(0.0, (height - 2 * frame.centerY) * d.toDouble()),
                    ).build(),
            ),
        )
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView({ view }, Modifier.fillMaxSize().semantics { contentDescription = label })
        if (failed) {
            Text(
                "通信できないため、地図を出せません", style = textStyle(13), color = c.ink,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 76.dp).clip(CircleShape).background(c.surface).padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}
