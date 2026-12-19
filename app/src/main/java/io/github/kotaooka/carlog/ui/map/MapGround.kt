package io.github.kotaooka.carlog.ui.map

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.kotaooka.carlog.ui.theme.CarTheme
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

private class Untouchable(context: Context) : FrameLayout(context) {
    override fun dispatchTouchEvent(event: MotionEvent) = false
}

data class MapCamera(val lat: Double, val lon: Double, val zoom: Double, val tilt: Double, val bearing: Double, val focusX: Float, val focusY: Float)

enum class MapState { LOADING, SHOWN, FAILED }

@Composable
fun rememberMapView(interactive: Boolean): MapView {
    val context = LocalContext.current
    val background = CarTheme.colors.land.toArgb()
    val view = remember {
        MapLibre.getInstance(context)
        MapView(
            context,
            MapLibreMapOptions.createFromAttributes(context)
                .textureMode(true).foregroundLoadColor(background)
                .attributionEnabled(false).logoEnabled(false).compassEnabled(false)
                .scrollGesturesEnabled(interactive).zoomGesturesEnabled(interactive).doubleTapGesturesEnabled(interactive)
                .quickZoomGesturesEnabled(interactive).rotateGesturesEnabled(false).tiltGesturesEnabled(false),
        ).apply {
            onCreate(null)
            if (!interactive) importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, view) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onPause()
            if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
            view.onDestroy()
        }
    }
    return view
}

@Composable
fun MapGround(camera: () -> MapCamera?, onState: (MapState) -> Unit, modifier: Modifier = Modifier) {
    val view = rememberMapView(interactive = false)
    val colors = CarTheme.colors
    val style = remember(colors) { mapStyle(colors) }
    val read by rememberUpdatedState(camera)
    val tell by rememberUpdatedState(onState)
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    DisposableEffect(view) {
        val failed = MapView.OnDidFailLoadingMapListener { tell(MapState.FAILED) }
        val shown = MapView.OnDidFinishRenderingMapListener { fully -> if (fully) tell(MapState.SHOWN) }
        view.addOnDidFailLoadingMapListener(failed)
        view.addOnDidFinishRenderingMapListener(shown)
        view.getMapAsync {
            it.setMaxPitchPreference(60.0)
            map = it
        }
        onDispose {
            view.removeOnDidFailLoadingMapListener(failed)
            view.removeOnDidFinishRenderingMapListener(shown)
        }
    }
    LaunchedEffect(map, style) { map?.setStyle(Style.Builder().fromJson(style)) }
    LaunchedEffect(map) {
        val m = map ?: return@LaunchedEffect
        snapshotFlow { read() }.collect { c ->
            if (c == null || view.width == 0) return@collect
            val w = view.width.toDouble()
            val h = view.height.toDouble()
            val x = c.focusX.toDouble()
            val y = c.focusY.toDouble()
            m.moveCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder().target(LatLng(c.lat, c.lon)).zoom(c.zoom).tilt(c.tilt).bearing(c.bearing)
                        .padding(maxOf(0.0, 2 * x - w), maxOf(0.0, 2 * y - h), maxOf(0.0, w - 2 * x), maxOf(0.0, h - 2 * y))
                        .build(),
                ),
            )
        }
    }
    AndroidView({ Untouchable(it).apply { addView(view) } }, modifier, onRelease = { it.removeAllViews() })
}
