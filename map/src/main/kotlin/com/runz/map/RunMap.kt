package com.runz.map

import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.runz.core.Fix
import com.runz.core.Zombie
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource

/** Where the map pictures (tiles) come from. */
object MapStyle {
    /**
     * OpenFreeMap's "liberty" style, with OpenStreetMap data. A placeholder until Rafiq and Ellia choose the tile
     * host. Whoever serves the tiles sees the phone's IP address and the area on screen, so the consent text must
     * name them (Ellia, 17 Nov 2026). Changing the host is changing this one line.
     */
    const val TILES = "https://tiles.openfreemap.org/styles/liberty"
}

private const val RUNNER = "runner"
private const val ZOMBIES = "zombies"
private const val ROUTE = "route"

/** How close the map starts: about a few streets around the runner. */
private const val ZOOM = 16.0

/**
 * The map during and after a run (FR-01, FR-05): the runner as a blue dot, the zombies as red dots, and the route
 * so far as a line. While [followRunner] is on, the map moves along with the runner.
 *
 * The dots are plain placeholders. TODO(Berk): your marker designs (zombie heads with a catch circle, the
 * runner's direction cone) can replace the layers below. Berk adds a map slot to his Run and Summary screens, and
 * app/RunZApp.kt then passes RunMap into it.
 *
 * The OpenStreetMap credit ("© OpenStreetMap contributors"), which its licence requires, is shown by MapLibre's
 * own credit button in the bottom corner. Keep it switched on, and keep the map inside the screen's safe area (for
 * example `Modifier.safeDrawingPadding()`), or the button ends up under Android's navigation bar.
 */
@Composable
fun RunMap(
    runner: Fix?,
    zombies: List<Zombie>,
    route: List<Fix>,
    modifier: Modifier = Modifier,
    followRunner: Boolean = true,
) {
    val context = LocalContext.current
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(null) }
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var centred by remember { mutableStateOf(false) }

    // MapView has to follow the screen's lifecycle, or it keeps drawing in the background.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }

    DisposableEffect(mapView) {
        mapView.getMapAsync { loaded ->
            loaded.setStyle(Style.Builder().fromUri(MapStyle.TILES)) { style ->
                addRunLayers(style)
                map = loaded
            }
        }
        onDispose { }
    }

    LaunchedEffect(map, runner, zombies, route) {
        val loaded = map ?: return@LaunchedEffect
        val style = loaded.style ?: return@LaunchedEffect
        style.getSourceAs<GeoJsonSource>(ROUTE)?.setGeoJson(MapGeoJson.route(route))
        style.getSourceAs<GeoJsonSource>(ZOMBIES)?.setGeoJson(MapGeoJson.zombies(zombies))
        style.getSourceAs<GeoJsonSource>(RUNNER)?.setGeoJson(MapGeoJson.runner(runner))
        if (runner != null && followRunner) {
            val update = CameraUpdateFactory.newLatLngZoom(LatLng(runner.lat, runner.lon), ZOOM)
            if (centred) loaded.easeCamera(update) else loaded.moveCamera(update)
            centred = true
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

/** The route first, then the zombies, then the runner on top. */
private fun addRunLayers(style: Style) {
    style.addSource(GeoJsonSource(ROUTE, MapGeoJson.EMPTY))
    style.addSource(GeoJsonSource(ZOMBIES, MapGeoJson.EMPTY))
    style.addSource(GeoJsonSource(RUNNER, MapGeoJson.EMPTY))
    style.addLayer(LineLayer(ROUTE, ROUTE).withProperties(lineColor(Color.rgb(30, 111, 217)), lineWidth(4f)))
    style.addLayer(
        CircleLayer(ZOMBIES, ZOMBIES).withProperties(
            circleColor(Color.rgb(229, 57, 53)), circleRadius(9f), circleStrokeColor(Color.WHITE), circleStrokeWidth(2f),
        ),
    )
    style.addLayer(
        CircleLayer(RUNNER, RUNNER).withProperties(
            circleColor(Color.rgb(30, 111, 217)), circleRadius(10f), circleStrokeColor(Color.WHITE), circleStrokeWidth(3f),
        ),
    )
}
