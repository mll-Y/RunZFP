package com.runz.map

import android.graphics.Color
import android.graphics.PointF
import android.view.Gravity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.runz.core.ChaseTarget
import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.Zombie
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.gestures.MoveGestureDetector
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleBlur
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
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
import kotlin.math.abs
import kotlin.math.roundToInt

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
private const val GOAL_ICON = "goal-icon"
private const val ZOMBIE_GLOW = "zombie-glow"
private const val CATCH_ZONE = "catch-zone"
private const val CATCH_ZONE_EDGE = "catch-zone-edge"
private const val RUNNER_GLOW = "runner-glow"

/** The zombies' and the pulse's red. */
private val ZOMBIE_RED: Int get() = Color.rgb(229, 57, 53)

/** The soft red glow around the runner while the pulse runs, as on runz.site (28% in the middle, fading out). */
private const val RUNNER_GLOW_OPACITY = 0.28f
private const val RUNNER_GLOW_DP = 70f

/** How far in from the map's edge the arrow's middle and the edge marker sit, in dp, and the arrow's half size. */
private const val ARROW_INSET_DP = 44
private const val MARKER_INSET_DP = 14
private const val ARROW_HALF_DP = 16

/**
 * How far the edge marker's middle stays from the map's corners, in dp, so its whole arc stays on the map (half the arc,
 * plus its glow), and how far past the screen's own edges the goal may be and still count as on the map, so the
 * pointers fade out once its icon and name show. Not under the run's text or buttons: hidden there.
 */
private const val MARKER_CORNER_GAP_DP = 34
private const val GOAL_NEAR_EDGE_DP = 22

/** How far clear of the run's text and buttons the goal must be to count as shown, in dp: half its 30 dp icon. */
private const val GOAL_CLEAR_DP = 15

/** How long the pointers take to fade out once the goal is on the map, or back in, in milliseconds. */
private const val POINTERS_FADE_MS = 300

/** The goal's ring, the same blue as the objective on Berk's run screen. */
private val GOAL_BLUE: Int get() = Color.rgb(0x19, 0x76, 0xD2)

/** How long the map takes to go back to the runner or the whole route after the button, in milliseconds. */
private const val BACK_MS = 500

/** The space around the route on the summary, in dp, so the line doesn't touch the edges. */
private const val FIT_PADDING_DP = 24

/** The compass's distance from the map's top-left corner, in dp, the same as the corner button's. */
private const val COMPASS_MARGIN_DP = 12

/**
 * The map before, during and after a run (FR-01, FR-05): the runner as a blue dot, the zombies as red dots, and the
 * route so far as a line, plain dots without a white outline (Rafiq, 8 Dec 2026). Each zombie has a soft red glow,
 * the look of Berk's radar (#48). During a run, a red pulse ripples out from the runner as on runz.site, quicker as the
 * nearest zombie comes closer (MapPulse). The [target], the next
 * supply, the warehouse or the safehouse, shows as a white dot in a blue ring with its name under it. Around the
 * runner, a faint red circle shows the [catchZoneM]: a zombie inside it is close enough to catch them, so a catch
 * never looks like it came from a distance. While [followRunner] is on, the map moves along with the runner. With
 * [fitRoute] on (the summary), it shows the whole route instead. Without a runner or a route, it shows the whole of
 * the Netherlands.
 * The dots move smoothly from one GPS position to the next instead of jumping (MapGlide).
 * [startAt] is where the map starts before the runner's first position: where the phone last knew it was.
 *
 * The runner can look around (Rafiq, 8 Dec 2026): dragging the map with one finger stops it following them, and a
 * button in the corner brings it back. Pinching and twisting keep it on the runner. A twisted map shows MapLibre's
 * compass (top left), which turns it back to north when tapped. Tilting is off. The rules are in MapCamera.
 * [onBearingChange] tells how far the map is turned, clockwise from north.
 *
 * [contentPadding] is how much of the map the screen covers with its text and buttons (the run screen lays the map
 * behind everything, Rafiq, 8 Dec 2026). The runner stays in the middle of the part that shows, and the credit, the
 * compass, the back button and the pointers stay in it too.
 *
 * With [goalArrow] (the run screen passes Berk's arrow), two pointers lead to the [target] while it's off the map
 * (MapPointers): the arrow, on the edge in the goal's direction from the middle of the map, so scrolling the way it
 * points brings the goal into view; and a blue edge marker where the line from the runner to the goal leaves the map.
 * Both fade out while the goal is on the map. With [goalIcon] (Berk's supply icon, for a supply), the goal shows as
 * that picture in place of the blue ring, with its name under it. The map draws it itself, so it stays glued to its
 * spot while the runner drags the map.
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
    catchZoneM: Double? = null,
    onBearingChange: (Float) -> Unit = {},
    goalArrow: (@Composable (Modifier, Float) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(),
    goalIcon: android.graphics.Bitmap? = null,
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

    // Where the map looks against where it belongs, and whether something other than following moves it now: a
    // finger, the compass or the button. Following waits for that, or it would undo the move halfway.
    val home = when {
        fitRoute -> MapCamera.Home.Route
        followRunner -> MapCamera.Home.Runner
        else -> MapCamera.Home.None
    }
    var look by remember { mutableStateOf(MapCamera.Look(home)) }
    var moving by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val currentRoute by rememberUpdatedState(route)
    val bearingChange by rememberUpdatedState(onBearingChange)
    val compassMarginPx = with(LocalDensity.current) { COMPASS_MARGIN_DP.dp.roundToPx() }

    // How much of the map the screen covers, in pixels: left, top, right, bottom.
    val layoutDirection = LocalLayoutDirection.current
    val covered = with(LocalDensity.current) {
        Covered(
            contentPadding.calculateStartPadding(layoutDirection).toPx(),
            contentPadding.calculateTopPadding().toPx(),
            contentPadding.calculateEndPadding(layoutDirection).toPx(),
            contentPadding.calculateBottomPadding().toPx(),
        )
    }
    val currentCovered by rememberUpdatedState(covered)

    // The goal's two pointers (MapPointers), worked out on the screen whenever the map or the runner moves.
    val pointing = goalArrow != null && !fitRoute
    val currentTarget by rememberUpdatedState(target)
    var shownRunner by remember { mutableStateOf(runner) }
    var placed by remember { mutableStateOf<MapPointers.Placed?>(null) }
    var runnerPx by remember { mutableStateOf<MapPointers.Point?>(null) }
    var uiBase by remember { mutableStateOf<UiBase?>(null) }
    val density = LocalDensity.current
    val arrowInsetPx = with(density) { ARROW_INSET_DP.dp.toPx() }
    val markerInsetPx = with(density) { MARKER_INSET_DP.dp.toPx() }
    val arrowHalfPx = with(density) { ARROW_HALF_DP.dp.roundToPx() }
    val markerCornerGapPx = with(density) { MARKER_CORNER_GAP_DP.dp.toPx() }
    val goalNearEdgePx = with(density) { GOAL_NEAR_EDGE_DP.dp.toPx() }
    val goalClearPx = with(density) { GOAL_CLEAR_DP.dp.toPx() }
    fun placePointers(loaded: MapLibreMap) {
        runnerPx = shownRunner?.takeIf { size != IntSize.Zero }?.let {
            val at = loaded.projection.toScreenLocation(LatLng(it.lat, it.lon))
            MapPointers.Point(at.x, at.y)
        }
        val goal = currentTarget
        if (goal == null || size == IntSize.Zero) {
            placed = null
            return
        }
        // Where the goal and the runner are on the screen, also when that's off the map. This takes the map's turn
        // into account, so a twisted map needs nothing extra.
        val screen = loaded.projection
        val goalAt = screen.toScreenLocation(LatLng(goal.lat, goal.lon))
        if (!pointing) {
            placed = null
            return
        }
        val runnerAt = shownRunner?.let { screen.toScreenLocation(LatLng(it.lat, it.lon)) }
        val c = currentCovered
        // The goal counts as shown a little past the screen's own edges, where its icon and name already show. Next to
        // the run's text or buttons only once its whole icon is clear of them: behind them it's hidden, and the round
        // pause button pokes up into the map.
        fun widen(coveredBy: Float) = if (coveredBy > 0f) -goalClearPx else goalNearEdgePx
        val area = MapPointers.Area(c.left, c.top, size.width - c.right, size.height - c.bottom)
        placed = MapPointers.place(
            area = area,
            runner = runnerAt?.let { MapPointers.Point(it.x, it.y) },
            goal = MapPointers.Point(goalAt.x, goalAt.y),
            arrowInset = arrowInsetPx,
            markerInset = markerInsetPx,
            markerCornerGap = markerCornerGapPx,
            goalShows = MapPointers.Area(
                area.left - widen(c.left),
                area.top - widen(c.top),
                area.right + widen(c.right),
                area.bottom + widen(c.bottom),
            ),
        )
    }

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
            loaded.uiSettings.isTiltGesturesEnabled = false
            // Top left, because Berk's arrow is in the top right of the run map.
            loaded.uiSettings.compassGravity = Gravity.TOP or Gravity.START
            loaded.uiSettings.setCompassMargins(compassMarginPx, compassMarginPx, compassMarginPx, compassMarginPx)
            // How far the map is turned, for Berk's arrow: during a twist each whole degree, and exactly at the end.
            // The app starts from north up.
            var toldBearing = 0.0
            fun tellBearing(exactly: Boolean) {
                val bearing = loaded.cameraPosition.bearing
                if (bearing != toldBearing && (exactly || abs(bearing - toldBearing) >= 1.0)) {
                    toldBearing = bearing
                    bearingChange(bearing.toFloat())
                }
            }
            loaded.addOnCameraMoveListener {
                tellBearing(exactly = false)
                placePointers(loaded)
            }
            var byFinger = false
            loaded.addOnCameraMoveStartedListener { reason ->
                moving = true
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                    byFinger = true
                    look = look.touched(MapCamera.Touch.Other)
                }
            }
            loaded.addOnMoveListener(object : MapLibreMap.OnMoveListener {
                override fun onMoveBegin(detector: MoveGestureDetector) {
                    if (detector.pointersCount == 1) look = look.touched(MapCamera.Touch.Drag)
                }

                override fun onMove(detector: MoveGestureDetector) = Unit

                override fun onMoveEnd(detector: MoveGestureDetector) = Unit
            })
            loaded.addOnCameraIdleListener {
                if (byFinger) look = look.settled(loaded.cameraPosition.zoom)
                byFinger = false
                moving = false
                tellBearing(exactly = true)
                placePointers(loaded)
            }
            // After every frame the map draws, the pulse and the pointers move with it, also during a drag.
            mapView.addOnDidFinishRenderingFrameListener { _, _, _ -> placePointers(loaded) }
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
        val loaded = map ?: return@LaunchedEffect
        val style = loaded.style ?: return@LaunchedEffect
        style.getSourceAs<GeoJsonSource>(TARGET)?.setGeoJson(MapGeoJson.target(target))
        placePointers(loaded)
    }

    // With Berk's supply icon, the goal shows as that picture: the blue ring hides and the name moves below it.
    LaunchedEffect(map, goalIcon) {
        val style = map?.style ?: return@LaunchedEffect
        val withIcon = goalIcon != null
        if (goalIcon != null) style.addImage(GOAL_ICON, goalIcon)
        val ring = if (withIcon) 0f else 1f
        style.getLayer(TARGET)?.setProperties(circleOpacity(ring), circleStrokeOpacity(ring))
        style.getLayer(GOAL_ICON)?.setProperties(iconOpacity(if (withIcon) 1f else 0f))
        style.getLayer(TARGET_LABEL)?.setProperties(textOffset(arrayOf(0f, if (withIcon) 1.6f else 1.2f)))
    }

    // The pointers' places depend on the map's size too.
    LaunchedEffect(map, size) {
        map?.let { placePointers(it) }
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

    // While the map follows the runner, pinching, twisting and the compass turn it around them, not around the fingers.
    // The runner is in the middle of the part of the map that shows.
    LaunchedEffect(map, look.follows, size, covered) {
        val loaded = map ?: return@LaunchedEffect
        val middle = PointF(
            (covered.left + size.width - covered.right) / 2f,
            (covered.top + size.height - covered.bottom) / 2f,
        )
        loaded.uiSettings.focalPoint = if (look.follows && size != IntSize.Zero) middle else null
    }

    // The screen's text and buttons cover part of the map: the camera centres on what shows, and the credit, the logo
    // and the compass move out from under them. The OpenStreetMap credit must stay visible (its licence).
    LaunchedEffect(map, covered) {
        val loaded = map ?: return@LaunchedEffect
        val ui = loaded.uiSettings
        val base = uiBase ?: UiBase(
            intArrayOf(ui.attributionMarginLeft, ui.attributionMarginTop, ui.attributionMarginRight, ui.attributionMarginBottom),
            intArrayOf(ui.logoMarginLeft, ui.logoMarginTop, ui.logoMarginRight, ui.logoMarginBottom),
            intArrayOf(ui.compassMarginLeft, ui.compassMarginTop, ui.compassMarginRight, ui.compassMarginBottom),
        ).also { uiBase = it }
        val top = covered.top.roundToInt()
        val bottom = covered.bottom.roundToInt()
        base.attribution.let { ui.setAttributionMargins(it[0], it[1], it[2], it[3] + bottom) }
        base.logo.let { ui.setLogoMargins(it[0], it[1], it[2], it[3] + bottom) }
        base.compass.let { ui.setCompassMargins(it[0], it[1] + top, it[2], it[3]) }
        loaded.moveCamera(
            CameraUpdateFactory.paddingTo(
                covered.left.toDouble(), covered.top.toDouble(), covered.right.toDouble(), covered.bottom.toDouble(),
            ),
        )
        placePointers(loaded)
    }

    // The catch zone's size, read by the drawing below without restarting it.
    val zoneM by rememberUpdatedState(catchZoneM)

    // The dots and the catch zone, and the map following the runner at their zoom, every frame of a glide.
    LaunchedEffect(map) {
        val loaded = map ?: return@LaunchedEffect
        snapshotFlow {
            val t = glide.value
            val follow = look.follows && !moving
            Frame(MapGlide.runner(fromRunner, toRunner, t), MapGlide.zombies(fromZombies, toZombies, t), follow, look.zoom, zoneM)
        }.collect { frame ->
            val style = loaded.style ?: return@collect
            style.getSourceAs<GeoJsonSource>(CATCH_ZONE)?.setGeoJson(MapGeoJson.catchZone(frame.runner, frame.catchZoneM))
            style.getSourceAs<GeoJsonSource>(ZOMBIES)?.setGeoJson(MapGeoJson.zombies(frame.zombies))
            style.getSourceAs<GeoJsonSource>(RUNNER)?.setGeoJson(MapGeoJson.runner(frame.runner))
            shownRunner = frame.runner
            if (frame.runner != null && frame.follow) {
                loaded.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(frame.runner.lat, frame.runner.lon), frame.zoom))
            }
            placePointers(loaded) // the runner moved, also when the map stays put
        }
    }

    // The red pulse around the runner during a run (MapPulse): a still glow on the map, and the rippling rings drawn
    // over it (RunnerPulse), quicker as the nearest zombie comes closer. Not on the summary's whole route, nor before
    // the first fix.
    val nearestM = nearestZombieM(toRunner, toZombies)
    val pulsing = runner != null && !fitRoute
    LaunchedEffect(map, pulsing) {
        val style = map?.style ?: return@LaunchedEffect
        style.getLayer(RUNNER_GLOW)?.setProperties(circleOpacity(if (pulsing) RUNNER_GLOW_OPACITY else 0f))
    }

    Box(modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize().onSizeChanged { size = it })
        val pulseAt = runnerPx
        if (pulsing && pulseAt != null) RunnerPulse(pulseAt, nearestM, Modifier.fillMaxSize())
        val shown = placed
        val pointersAlpha by animateFloatAsState(
            targetValue = if (shown != null && !shown.goalOnMap) 1f else 0f,
            animationSpec = tween(POINTERS_FADE_MS),
            label = "pointers",
        )
        if (shown != null && goalArrow != null) {
            GoalEdgeMarker(shown.marker, Modifier.fillMaxSize().graphicsLayer { alpha = pointersAlpha })
            val arrowAt = Modifier.offset {
                IntOffset(shown.arrow.at.x.roundToInt() - arrowHalfPx, shown.arrow.at.y.roundToInt() - arrowHalfPx)
            }
            goalArrow(arrowAt.graphicsLayer { alpha = pointersAlpha }, shown.arrow.angleDeg)
        }
        if (look.away) {
            MapBackButton(
                home = home,
                onClick = back@{
                    val loaded = map ?: return@back
                    look = look.back()
                    if (home == MapCamera.Home.Runner) {
                        // Back on the runner, at the zoom they had while it followed them. The twist stays.
                        val at = MapGlide.runner(fromRunner, toRunner, glide.value) ?: return@back
                        val update = CameraUpdateFactory.newLatLngZoom(LatLng(at.lat, at.lon), look.zoom)
                        loaded.easeCamera(update, BACK_MS)
                    } else {
                        val area = MapCamera.bounds(currentRoute) ?: return@back
                        val bounds = LatLngBounds.from(area.north, area.east, area.south, area.west)
                        loaded.easeCamera(CameraUpdateFactory.newLatLngBounds(bounds, fitPaddingPx), BACK_MS)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(contentPadding)
                    .padding(12.dp),
            )
        }
    }
}

/** How much of the map the screen covers with its text and buttons, in pixels on each side. */
private data class Covered(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** MapLibre's own margins for its credit, logo and compass, before the covered part is added to them. */
private class UiBase(val attribution: IntArray, val logo: IntArray, val compass: IntArray)

/** How far the nearest zombie is from the runner, in metres, or null without a runner or zombies. */
private fun nearestZombieM(runner: Fix?, zombies: List<Zombie>): Double? =
    runner?.let { at -> zombies.minOfOrNull { Geo.distanceM(at.lat, at.lon, it.lat, it.lon) } }

/** What one frame of a glide shows, and whether the map moves along with the runner, at which zoom. */
private data class Frame(
    val runner: Fix?,
    val zombies: List<Zombie>,
    val follow: Boolean,
    val zoom: Double,
    val catchZoneM: Double?,
)

/**
 * The route first, then the catch zone, the runner's glow, the goal and its name, then the zombies' glow and dots,
 * and the runner on top. The runner's glow starts hidden: it shows during a run.
 */
private fun addRunLayers(style: Style) {
    style.addSource(GeoJsonSource(ROUTE, MapGeoJson.EMPTY))
    style.addSource(GeoJsonSource(CATCH_ZONE, MapGeoJson.EMPTY))
    style.addSource(GeoJsonSource(TARGET, MapGeoJson.EMPTY))
    style.addSource(GeoJsonSource(ZOMBIES, MapGeoJson.EMPTY))
    style.addSource(GeoJsonSource(RUNNER, MapGeoJson.EMPTY))
    val glow = CircleLayer(RUNNER_GLOW, RUNNER).withProperties(
        circleColor(ZOMBIE_RED), circleRadius(RUNNER_GLOW_DP), circleBlur(1f), circleOpacity(0f),
    )
    style.addLayer(LineLayer(ROUTE, ROUTE).withProperties(lineColor(Color.rgb(30, 111, 217)), lineWidth(4f)))
    style.addLayer(FillLayer(CATCH_ZONE, CATCH_ZONE).withProperties(fillColor(Color.rgb(229, 57, 53)), fillOpacity(0.12f)))
    style.addLayer(
        LineLayer(CATCH_ZONE_EDGE, CATCH_ZONE).withProperties(
            lineColor(Color.rgb(229, 57, 53)), lineOpacity(0.6f), lineWidth(1.5f),
        ),
    )
    style.addLayer(glow)
    style.addLayer(
        CircleLayer(TARGET, TARGET).withProperties(
            circleColor(Color.WHITE), circleRadius(8f), circleStrokeColor(GOAL_BLUE), circleStrokeWidth(5f),
        ),
    )
    // Berk's supply icon, when the app gives one (RunMap's goalIcon); hidden until then.
    style.addLayer(
        SymbolLayer(GOAL_ICON, TARGET).withProperties(
            iconImage(GOAL_ICON), iconAllowOverlap(true), iconIgnorePlacement(true), iconOpacity(0f),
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
            circleColor(ZOMBIE_RED), circleRadius(28f), circleBlur(0.9f), circleOpacity(0.75f),
        ),
    )
    style.addLayer(
        CircleLayer(ZOMBIES, ZOMBIES).withProperties(
            circleColor(ZOMBIE_RED), circleRadius(9f),
        ),
    )
    style.addLayer(
        CircleLayer(RUNNER, RUNNER).withProperties(
            circleColor(Color.rgb(30, 111, 217)), circleRadius(10f),
        ),
    )
}
