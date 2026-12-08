package com.runz.map

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** The zombies' red, the same as their dots on the map. */
private val PULSE_RED = Color(0xFFE53935)

/** The rings are redrawn at most this often, in milliseconds (25 times a second): smooth, and kind to the battery. */
private const val FRAME_MS = 40L

/**
 * The two red rings rippling out from the runner (MapPulse), drawn over the map at [at], where the runner is on the
 * screen. Drawn here, not as map layers, so the map itself only redraws when it moves: redrawing the whole map many
 * times a second for the rings would cost a phone battery.
 *
 * @param nearestM how far the nearest zombie is, for the ripples' pace; read every frame without restarting.
 */
@Composable
internal fun RunnerPulse(at: MapPointers.Point, nearestM: Double?, modifier: Modifier = Modifier) {
    val nearest by rememberUpdatedState(nearestM)
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        // The ripple goes on from where it is when its pace changes, so it never jumps.
        var last = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            if (now - last < FRAME_MS) continue
            phase = (phase + (now - last).toFloat() / MapPulse.periodMs(nearest)) % 1f
            last = now
        }
    }
    Canvas(modifier) {
        val centre = Offset(at.x, at.y)
        for (i in 0..1) {
            val ring = MapPulse.ring((phase + i * 0.5f) % 1f)
            drawCircle(
                color = PULSE_RED.copy(alpha = ring.opacity),
                radius = ring.radiusDp.dp.toPx(),
                center = centre,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}
