package com.runz.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.runz.core.ChaseState
import com.runz.core.ChaseTarget
import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.RunState
import com.runz.core.Zombie
import com.runz.ui.theme.RunZTheme
import com.runz.ui.theme.ZombieRed
import kotlin.math.hypot
import kotlin.math.min
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalContext

/**
 * Run screen: the zombies as red dots on a map around the runner (FR-01, FR-05), the lives left as hearts (FR-07),
 * with Pause/Resume and Stop.
 *
 * @param map the map, filled in by the app with RunMap from map/ (map integration is Raf's, project plan), so this
 *  module doesn't need the map library. It fills the whole screen behind the text and the buttons (Rafiq, 8 Dec 2026),
 *  and gets how much of it they cover, so the runner stays in the part that shows. Without one (in the preview, or
 *  when the runner said no to the map), a plain radar shows the runner in the middle, on the map's dark ground.
 * @param caughtRecently a zombie caught the runner a moment ago: the screen says so for a few seconds, with the lives
 *  left, instead of only for the one GPS position the catch happened on.
 *
 * TODO(Berk): readable markers (NFR-03). Keep the map slot. The sound and vibration cues (FR-18) play from RunService,
 * not from this screen, so they also play with the screen off.
 */
/** How far the round pause button pokes up out of the bottom bar (its box is 84 dp, the bar 64 dp). */
private val PAUSE_OVERHANG = 20.dp

/** The map's own dark ground (MapStyle.GROUND in map/), behind the map and the radar, so white text always reads. */
private val MAP_GROUND = Color(0xFF151518)

@Composable
fun RunScreen(
    state: RunState,
    runner: Fix?,
    chase: ChaseState?,
    distanceM: Double,
    elapsedS: Long,
    gpsLost: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    gamemode: String = "Survival",
    suppliesCollected: Int = 0,
    suppliesTotal: Int = 5,
    safehouseRemainingM: Double = 0.0,
    map: (@Composable (Modifier, PaddingValues) -> Unit)? = null,
    caughtRecently: Boolean = chase?.caught == true,
) {
    val isPaused = state == RunState.Paused
    val objectiveBlue = Color(0xFF1976D2)

    // The map fills the whole screen behind the text and the buttons (Rafiq, 8 Dec 2026). The text is white over a
    // dark fade, so it reads over the map. The map is told how much the text and the bar cover.
    val density = LocalDensity.current
    var textHeightPx by remember { mutableIntStateOf(0) }
    var barHeightPx by remember { mutableIntStateOf(0) }
    // The pause button pokes 20 dp up out of the bar; that strip still shows the map.
    val covered = with(density) {
        PaddingValues(top = textHeightPx.toDp(), bottom = (barHeightPx.toDp() - PAUSE_OVERHANG).coerceAtLeast(0.dp))
    }
    val onMap = TextStyle(color = Color.White, shadow = Shadow(Color.Black, Offset(0f, 1f), blurRadius = 6f))

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MAP_GROUND),
    ) {
        if (map != null) {
            map(Modifier.fillMaxSize(), covered)
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(covered)) {
                ChaseView(
                    runner = runner,
                    zombies = chase?.zombies.orEmpty(),
                    target = chase?.target,
                    catchZoneM = chase?.catchZoneM,
                    targetColor = objectiveBlue,
                    modifier = Modifier.fillMaxSize(),
                )
                // Berk's arrow (#48) on the radar, pointing from the runner to the next supply, the warehouse or the
                // safehouse. On the real map, the map places it itself (RunMap's goalArrow): it moves along the edge
                // as the runner scrolls, so here it's only for the radar, which can't be scrolled or turned.
                val target = chase?.target
                if (runner != null && target != null) {
                    SupplyArrow(
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                        angleDeg = arrowDeg(Geo.bearingDeg(runner.lat, runner.lon, target.lat, target.lon), 0f),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.8f),
                        0.75f to Color.Black.copy(alpha = 0.45f),
                        1f to Color.Transparent,
                    ),
                )
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 28.dp)
                .onSizeChanged { textHeightPx = it.height },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (isPaused) "Paused" else "Running", style = MaterialTheme.typography.headlineMedium.merge(onMap))
            Text(
                "${formatDuration(elapsedS)}   ${formatDistance(distanceM)}",
                style = MaterialTheme.typography.titleLarge.merge(onMap),
            )
            chase?.objective?.let { Text(it, style = MaterialTheme.typography.titleMedium.merge(onMap)) }
            chase?.target?.let { target ->
                val targetDistance = runner?.let { Geo.distanceM(it.lat, it.lon, target.lat, target.lon) }
                Text(
                    "Next: ${target.name}${targetDistance?.let { " · ${formatDistance(it)}" }.orEmpty()}",
                    style = MaterialTheme.typography.bodyLarge.merge(onMap),
                )
            }
            val nearest = chase?.nearestM
            Text(
                when {
                    gpsLost -> "GPS signal lost"
                    caughtRecently -> caughtText(chase?.livesLeft)
                    nearest != null -> "Nearest zombie: ${nearest.toInt()} m"
                    else -> "Waiting for GPS..."
                },
                style = MaterialTheme.typography.titleMedium.merge(onMap),
            )
        }

        // Bottom Bar, over the map
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { barHeightPx = it.height }
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isPaused) {
                OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier.padding(bottom = 8.dp),
                    // Over the map: white on a dark backing, so it reads.
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.6f),
                        contentColor = Color.White,
                    ),
                    border = BorderStroke(1.dp, Color.White),
                ) {
                    Text("Stop")
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp),
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(Color(0xFFF2F2F2))
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Left: 3 heart icons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val activeHearts = redHearts(chase)
                        repeat(HEARTS) { index ->
                            HeartPulseIcon(
                                active = index < activeHearts,
                                modifier = Modifier
                                    .size(30.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(68.dp))

                    // Right: Gamemode-specific progress indicator
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when (gamemode) {
                            "Supply Run" -> {
                                Text(
                                    text = "$suppliesCollected/$suppliesTotal",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = objectiveBlue,
                                )
                                Icon(
                                    imageVector = Icons.Filled.Inventory2,
                                    contentDescription = "Supplies collected",
                                    tint = objectiveBlue,
                                    modifier = Modifier.size(24.dp),
                                )
                            }

                            "Safe house" -> {
                                Text(
                                    text = formatDistance(safehouseRemainingM),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = objectiveBlue,
                                )
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = "Distance to safe house",
                                    tint = objectiveBlue,
                                    modifier = Modifier.size(24.dp),
                                )
                            }

                            else -> {
                                Text(
                                    text = formatDistance(distanceM),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF1C1C1C),
                                )
                                RunnerIcon(
                                    modifier = Modifier.size(24.dp),
                                    tint = Color(0xFF1C1C1C),
                                )
                            }
                        }
                    }
                }

                // Center overlapping red Pause / Resume circle button
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFC62828))
                        .border(3.dp, Color(0xFF8E1616), CircleShape)
                        .clickable {
                            if (isPaused) onResume() else onPause()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isPaused) {
                        Canvas(modifier = Modifier.size(26.dp)) {
                            val path = Path().apply {
                                moveTo(size.width * 0.22f, size.height * 0.15f)
                                lineTo(size.width * 0.88f, size.height * 0.5f)
                                lineTo(size.width * 0.22f, size.height * 0.85f)
                                close()
                            }
                            drawPath(path = path, color = Color.White)
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(6.dp)
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White),
                            )
                            Box(
                                modifier = Modifier
                                    .width(6.dp)
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White),
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val HEARTS = 3

/**
 * Which way the arrow points on the screen, in degrees clockwise from straight up (0 to 360): the compass direction
 * to the goal ([bearingDeg]) less how far the runner turned the map ([mapBearingDeg]).
 */
internal fun arrowDeg(bearingDeg: Double, mapBearingDeg: Float): Float =
    (((bearingDeg - mapBearingDeg) % 360 + 360) % 360).toFloat()

/**
 * FR-07: how many hearts are red, which is the lives the runner still has (Denzel: 3, one less after each catch).
 * Before the first fix there is no chase yet, so all hearts are red.
 */
internal fun redHearts(chase: ChaseState?): Int = (chase?.livesLeft ?: HEARTS).coerceIn(0, HEARTS)

/** FR-07: what the screen says right after a catch. The last life ends the run, so the summary says that one. */
internal fun caughtText(livesLeft: Int?): String = when {
    livesLeft == null || livesLeft <= 0 -> "Caught!"
    livesLeft == 1 -> "Caught! 1 life left"
    else -> "Caught! $livesLeft lives left"
}

@Composable
private fun HeartPulseIcon(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val heartColor = if (active) Color(0xFFD9534F) else Color(0xFFBDBDBD)

    Icon(
        imageVector = Icons.Filled.Favorite,
        contentDescription = null,
        tint = heartColor,
        modifier = modifier,
    )
}

@Composable
private fun RunnerIcon(
    modifier: Modifier = Modifier,
    tint: Color = Color.Black,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 2.4.dp.toPx()

        drawCircle(
            color = tint,
            radius = w * 0.11f,
            center = Offset(w * 0.64f, h * 0.20f),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.60f, h * 0.31f),
            end = Offset(w * 0.46f, h * 0.56f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.56f, h * 0.36f),
            end = Offset(w * 0.76f, h * 0.45f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.56f, h * 0.36f),
            end = Offset(w * 0.38f, h * 0.44f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.46f, h * 0.56f),
            end = Offset(w * 0.68f, h * 0.68f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.68f, h * 0.68f),
            end = Offset(w * 0.74f, h * 0.88f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.46f, h * 0.56f),
            end = Offset(w * 0.28f, h * 0.72f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.28f, h * 0.72f),
            end = Offset(w * 0.18f, h * 0.88f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * A supply on the run map: Berk's supply icon (the box in the bottom bar, #48), blue on a white badge so it stands
 * out on the dark map, as a picture the map draws itself (RunMap's goalIcon), so it stays glued to its spot when the
 * runner drags the map. 30 dp across.
 */
@Composable
fun rememberSupplyMarker(): android.graphics.Bitmap {
    val box = rememberVectorPainter(Icons.Filled.Inventory2)
    val density = LocalDensity.current
    val dpi = LocalContext.current.resources.displayMetrics.densityDpi
    return remember(box, density, dpi) {
        val sizePx = with(density) { 30.dp.roundToPx() }
        val picture = ImageBitmap(sizePx, sizePx)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(picture), Size(sizePx.toFloat(), sizePx.toFloat())) {
            val border = with(density) { 2.dp.toPx() }
            drawCircle(Color.White)
            drawCircle(OBJECTIVE_BLUE, radius = size.minDimension / 2 - border / 2, style = Stroke(border))
            val icon = with(density) { 18.dp.toPx() }
            translate((size.width - icon) / 2, (size.height - icon) / 2) {
                with(box) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(OBJECTIVE_BLUE)) }
            }
        }
        // The map sizes a picture by its density, so 30 dp stays 30 dp on every phone.
        picture.asAndroidBitmap().apply { this.density = dpi }
    }
}

/** The objective's blue, as in the bottom bar. */
private val OBJECTIVE_BLUE = Color(0xFF1976D2)

@Composable
fun SupplyArrow(
    modifier: Modifier = Modifier,
    angleDeg: Float = 0f,
    tint: Color = Color(0xFF1976D2),
) {
    Canvas(
        modifier = modifier
            .size(32.dp)
            .rotate(angleDeg),
    ) {
        val w = size.width
        val h = size.height

        // Soft circular backdrop so the arrow stays readable over map/radar lines
        drawCircle(
            color = tint.copy(alpha = 0.16f),
            radius = min(w, h) * 0.48f,
            center = Offset(w / 2f, h / 2f),
        )

        // Crisp pointed arrow pointing upward (0 deg)
        val arrowPath = Path().apply {
            moveTo(w * 0.50f, h * 0.14f) // Tip
            lineTo(w * 0.80f, h * 0.62f) // Right wing
            lineTo(w * 0.60f, h * 0.62f) // Right shaft notch
            lineTo(w * 0.60f, h * 0.86f) // Bottom right
            lineTo(w * 0.40f, h * 0.86f) // Bottom left
            lineTo(w * 0.40f, h * 0.62f) // Left shaft notch
            lineTo(w * 0.20f, h * 0.62f) // Left wing
            close()
        }

        drawPath(
            path = arrowPath,
            color = tint,
        )
        drawPath(
            path = arrowPath,
            color = Color(0xFF1C1C1C),
            style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round),
        )
    }
}

/**
 * Draws the runner in the middle with the catch zone around them, each zombie at its real offset in metres, and the
 * next goal (a supply, the warehouse or the safehouse). Zombies and the goal further away than [viewRadiusM] are
 * drawn on the edge of the circle. A zombie inside the red circle is close enough to catch the runner.
 */
@Composable
private fun ChaseView(
    runner: Fix?,
    zombies: List<Zombie>,
    target: ChaseTarget?,
    catchZoneM: Double?,
    targetColor: Color,
    modifier: Modifier,
    viewRadiusM: Double = 120.0,
) {
    val runnerColor = MaterialTheme.colorScheme.primary
    val ringColor = MaterialTheme.colorScheme.outline
    Canvas(modifier) {
        val centre = Offset(size.width / 2, size.height / 2)
        val radiusPx = min(size.width, size.height) / 2 * 0.9f
        val pxPerM = radiusPx / viewRadiusM
        drawCircle(ringColor, radius = radiusPx, center = centre, style = Stroke(width = 2f))
        if (runner == null) return@Canvas

        // Where a point is on the radar, kept on the edge when it's farther than the radar shows.
        fun onRadar(lat: Double, lon: Double): Offset {
            var (east, north) = Geo.offsetM(runner.lat, runner.lon, lat, lon)
            val distance = hypot(east, north)
            if (distance > viewRadiusM) {
                east *= viewRadiusM / distance
                north *= viewRadiusM / distance
            }
            // Screen y grows downwards, so north is minus.
            return Offset(centre.x + (east * pxPerM).toFloat(), centre.y - (north * pxPerM).toFloat())
        }

        // The catch zone: a zombie inside it can catch the runner.
        catchZoneM?.let { zone ->
            val zonePx = (zone * pxPerM).toFloat()
            drawCircle(ZombieRed.copy(alpha = 0.10f), radius = zonePx, center = centre)
            drawCircle(ZombieRed.copy(alpha = 0.55f), radius = zonePx, center = centre, style = Stroke(width = 3f))
        }

        // The next goal.
        target?.let { goal ->
            val position = onRadar(goal.lat, goal.lon)
            drawCircle(Color.White, radius = 20f, center = position)
            drawCircle(targetColor, radius = 20f, center = position, style = Stroke(width = 8f))
        }

        for (zombie in zombies) {
            val position = onRadar(zombie.lat, zombie.lon)
            val glowRadius = 43f

            // zombies
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ZombieRed.copy(alpha = 0.55f),
                        ZombieRed.copy(alpha = 0.25f),
                        Color.Transparent,
                    ),
                    center = position,
                    radius = glowRadius,
                ),
                radius = glowRadius,
                center = position,
            )
            drawCircle(
                color = ZombieRed,
                radius = 18f,
                center = position,
            )
        }
        // runner
        drawCircle(
            color = Color.Blue,
            radius = 22f,
            center = centre,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RunScreenPreview() {
    val runner = Fix(52.0, 5.0, 5f, 3f, 0)
    val zombies = listOf(Zombie(0, 51.9996, 4.9995), Zombie(1, 51.9993, 5.0), Zombie(2, 52.0003, 5.0008))
    RunZTheme {
        RunScreen(
            state = RunState.Running,
            runner = runner,
            chase = ChaseState(zombies, nearestM = 45.0, caught = false),
            distanceM = 640.0,
            elapsedS = 214,
            gpsLost = false,
            onPause = {}, onResume = {}, onStop = {},
        )
    }
}