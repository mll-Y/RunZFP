package com.runz.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.runz.core.ChaseState
import com.runz.core.Fix
import com.runz.core.Geo
import com.runz.core.RunState
import com.runz.core.Zombie
import com.runz.ui.theme.RunZTheme
import com.runz.ui.theme.ZombieRed
import kotlin.math.hypot
import kotlin.math.min

/**
 * Placeholder Run screen: the runner in the middle and the zombies as red dots around them (FR-01, FR-05),
 * with Pause/Resume and Stop.
 *
 * There is no map yet: which map to use is still open. TODO(Berk): the real Run screen (map, readable markers,
 * an easy-to-reach pause button, sound and vibration cues, NFR-03, FR-18). Map integration is Raf's (project plan).
 */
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
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (state == RunState.Paused) "Paused" else "Running", style = MaterialTheme.typography.headlineMedium)
        Text("${formatDuration(elapsedS)}   ${formatDistance(distanceM)}", style = MaterialTheme.typography.titleLarge)
        val nearest = chase?.nearestM
        Text(
            when {
                gpsLost -> "GPS signal lost"
                chase?.caught == true -> "Caught!"
                nearest != null -> "Nearest zombie: ${nearest.toInt()} m"
                else -> "Waiting for GPS..."
            },
            style = MaterialTheme.typography.titleMedium,
        )
        ChaseView(runner, chase?.zombies.orEmpty(), Modifier.fillMaxWidth().weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val buttonModifier = Modifier.weight(1f).height(72.dp)
            if (state == RunState.Paused) {
                Button(onClick = onResume, modifier = buttonModifier) { Text("Resume") }
            } else {
                Button(onClick = onPause, modifier = buttonModifier) { Text("Pause") }
            }
            OutlinedButton(onClick = onStop, modifier = buttonModifier) { Text("Stop") }
        }
    }
}

/**
 * Draws the runner in the middle and each zombie at its real offset in metres.
 * Zombies further away than [viewRadiusM] are drawn on the edge of the circle.
 */
@Composable
private fun ChaseView(runner: Fix?, zombies: List<Zombie>, modifier: Modifier, viewRadiusM: Double = 120.0) {
    val runnerColor = MaterialTheme.colorScheme.primary
    val ringColor = MaterialTheme.colorScheme.outline
    Canvas(modifier) {
        val centre = Offset(size.width / 2, size.height / 2)
        val radiusPx = min(size.width, size.height) / 2 * 0.9f
        val pxPerM = radiusPx / viewRadiusM
        drawCircle(ringColor, radius = radiusPx, center = centre, style = Stroke(width = 2f))
        if (runner == null) return@Canvas
        for (zombie in zombies) {
            var (east, north) = Geo.offsetM(runner.lat, runner.lon, zombie.lat, zombie.lon)
            val distance = hypot(east, north)
            if (distance > viewRadiusM) {
                east *= viewRadiusM / distance
                north *= viewRadiusM / distance
            }
            // Screen y grows downwards, so north is minus.
            val position = Offset(centre.x + (east * pxPerM).toFloat(), centre.y - (north * pxPerM).toFloat())
            drawCircle(ZombieRed, radius = 18f, center = position)
        }
        drawCircle(runnerColor, radius = 22f, center = centre)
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
