package com.runz.map

import android.graphics.Color
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.runz.core.ChaseTarget
import com.runz.core.Fix
import com.runz.core.Zombie
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleBlur
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textAnchor
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.textOffset
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.sources.GeoJsonSource

/** How the map looks, and where its pictures (tiles) come from. */
object MapStyle {
    /**
     * RunZ's own dark style (Rafiq, 30 Nov 2026), in the app (map/src/main/assets/runz-dark-premium.json). It's
     * based on OpenFreeMap's Dark, with OpenStreetMap data, and its tiles, fonts and icons still come from
     * OpenFreeMap. That host is a placeholder until Rafiq and Ellia choose one. Whoever serves the tiles sees the
     * phone's IP address and the area on screen, so the consent text must name them (Ellia, 17 Nov 2026).
     * Changing the look is changing the file; changing the host is changing the URLs in it.
     */
    const val TILES = "asset://runz-dark-premium.json"

    /** The style's ground colour, shown while the style loads, so the map doesn't flash white or black first. */
    val GROUND: Int get() = Color.rgb(0x15, 0x15, 0x18)
}

private const val RUNNER = "runner"
private const val ZOMBIES = "zombies"
private const val ROUTE = "route"
private const val TARGET = "target"
private const val TARGET_LABEL = "target-label"
private const val ZOMBIE_GLOW = "zombie-glow"

/** The goal's ring, the same blue as the objective on Berk's run screen. */
private val GOAL_BLUE: Int get() = Color.rgb(0x19, 0x76, 0xD2)

/** How close the map starts: about a few streets around the runner. */
private const val ZOOM = MapCamera.RUN_ZOOM

/** The space around the route on the summary, in dp, so the line doesn't touch the edges. */
private const val FIT_PADDING_DP = 24

/**
 * The map before, during and after a run (FR-01, FR-05): the runner as a blue dot, the zombies as red dots, and the
 * route so far as a line. Each zombie has a soft red glow, the look of Berk's radar (#48). The [target], the next
 * supply, the warehouse or the safehouse, shows as a white dot in a blue ring with its name under it.
 * While [followRunner] is on, the map moves along with the runner. With [fitRoute] on (the
 * summary), it shows the whole route instead. Without a runner or a route, it shows the whole of the Netherlands.
 * The dots move smoothly from one GPS position to the next instead of jumping (MapGlide).
 * [startAt] is where the map starts before the runner's first position: where the phone last knew it was.
 *
 * The app passes it into the map slots of Berk's screens (app/RunZApp.kt): the Create Game box, the Run screen and
 * the Summary. The dots are plain placeholders. TODO(Berk): your marker designs (zombie heads with a catch circle,
 * the runner's direction cone) can replace the layers below.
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
    fitRoute: Boolean = false,
    startAt: Fix? = null,
    target: ChaseTarget? = null,
) {
    val context = LocalContext.current
    val mapView = remember {
        MapLibre.getInstance(context)
        // Start on the runner, or where the phone last knew it was, or else on the whole country, so the map doesn't
        // flash the whole world first, and the tiles around the runner already load while the GPS finds them.
        val view = MapCamera.start(runner, startAt)
        val start = CameraPosition.Builder().target(LatLng(view.lat, view.lon)).zoom(view.zoom).build()
        MapView(context, MapLibreMapOptions.createFromAttributes(context).camera(start).foregroundLoadColor(MapStyle.GROUND)).apply { onCreate(null) }
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    val fitPaddingPx = with(LocalDensity.current) { FIT_PADDING_DP.dp.roundToPx() }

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

    // Each new position starts a glide from where the dots show now to where they are now.
    val glide = remember { Animatable(1f) }
    var fromRunner by remember { mutableStateOf(runner) }
    var fromZombies by remember { mutableStateOf(zombies) }
    var toRunner by remember { mutableStateOf(runner) }
    var toZombies by remember { mutableStateOf(zombies) }
    LaunchedEffect(runner, zombies) {
        if (runner == toRunner && zombies == toZombies) return@LaunchedEffect
        val t = glide.value // a new position while still moving: go on from where the dots are, without a jump back
        fromRunner = MapGlide.runner(fromRunner, toRunner, t)
        fromZombies = MapGlide.zombies(fromZombies, toZombies, t)
        toRunner = runner
        toZombies = zombies
        glide.snapTo(0f)
        glide.animateTo(1f, tween(MapGlide.MS, easing = LinearEasing))
    }

    // The goal moves only when the runner reaches it and the next one shows.
    LaunchedEffect(map, target) {
        val style = map?.style ?: return@LaunchedEffect
        style.getSourceAs<GeoJsonSource>(TARGET)?.setGeoJson(MapGeoJson.target(target))
    }

    // The route line and the summary's view change only with a new position.
    LaunchedEffect(map, route) {
        val loaded = map ?: return@LaunchedEffect
        val style = loaded.style ?: return@LaunchedEffect
        style.getSourceAs<GeoJsonSource>(ROUTE)?.setGeoJson(MapGeoJson.route(route))
        val area = if (fitRoute) MapCamera.bounds(route) else null
        if (area != null) {
            val bounds = LatLngBounds.from(area.north, area.east, area.south, area.west)
            loaded.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, fitPaddingPx))
        }
    }

    // The dots, and the map following the runner, every frame of a glide.
    LaunchedEffect(map) {
        val loaded = map ?: return@LaunchedEffect
        snapshotFlow {
            val t = glide.value
            MapGlide.runner(fromRunner, toRunner, t) to MapGlide.zombies(fromZombies, toZombies, t)
        }.collect { (shownRunner, shownZombies) ->
            val style = loaded.style ?: return@collect
            style.getSourceAs<GeoJsonSource>(ZOMBIES)?.setGeoJson(MapGeoJson.zombies(shownZombies))
            style.getSourceAs<GeoJsonSource>(RUNNER)?.setGeoJson(MapGeoJson.runner(shownRunner))
            if (shownRunner != null && followRunner && !fitRoute) {
                loaded.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(shownRunner.lat, shownRunner.lon), ZOOM))
            }
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

/** The route first, then the goal and its name, then the zombies' glow and dots, then the runner on top. */
private fun addRunLayers(style: Style) {
    style.addSource(GeoJsonSource(ROUTE, MapGeoJson.EMPTY))
    style.addSource(GeoJsonSource(TARGET, MapGeoJson.EMPTY))
    style.addSource(GeoJsonSource(ZOMBIES, MapGeoJson.EMPTY))
    style.addSource(GeoJsonSource(RUNNER, MapGeoJson.EMPTY))
    style.addLayer(LineLayer(ROUTE, ROUTE).withProperties(lineColor(Color.rgb(30, 111, 217)), lineWidth(4f)))
    style.addLayer(
        CircleLayer(TARGET, TARGET).withProperties(
            circleColor(Color.WHITE), circleRadius(8f), circleStrokeColor(GOAL_BLUE), circleStrokeWidth(5f),
        ),
    )
    style.addLayer(
        SymbolLayer(TARGET_LABEL, TARGET).withProperties(
            textField(get("name")),
            textFont(arrayOf("Noto Sans Regular")), // the only font the map's style loads
            textSize(13f),
            textColor(Color.WHITE),
            textHaloColor(MapStyle.GROUND),
            textHaloWidth(1.5f),
            textAnchor(Property.TEXT_ANCHOR_TOP),
            textOffset(arrayOf(0f, 1.2f)),
            textAllowOverlap(true),
            textIgnorePlacement(true),
        ),
    )
    // Under the zombie dots: Berk's glow, a soft red circle fading out at about 2.5 times the dot's size (his radar:
    // 43 px around an 18 px dot).
    style.addLayer(
        CircleLayer(ZOMBIE_GLOW, ZOMBIES).withProperties(
            circleColor(Color.rgb(229, 57, 53)), circleRadius(28f), circleBlur(0.9f), circleOpacity(0.75f),
        ),
    )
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
