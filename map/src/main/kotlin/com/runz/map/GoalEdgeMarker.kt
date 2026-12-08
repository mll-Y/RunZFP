package com.runz.map

import androidx.compose.foundation.Canvas
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** The goal's blue, the same as the objective on Berk's run screen. */
private val GOAL = Color(0xFF1976D2)

/** How round the arc is (its circle's radius) and how far it reaches either side of the pointer, in degrees. */
private const val ARC_RADIUS_DP = 56f
private const val ARC_HALF_DEG = 22f

/**
 * The edge marker (MapPointers): a glowing blue arc lying flat along the map's edge, with a small tip pointing the
 * exact way to the goal, like a game's off-screen marker. [marker] is where it sits, on which edge, and which way the
 * goal is.
 */
@Composable
internal fun GoalEdgeMarker(marker: MapPointers.Pointer, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val radius = ARC_RADIUS_DP.dp.toPx()
        val at = Offset(marker.at.x, marker.at.y)
        // The arc bulges out square to its edge, so it lies flat along it.
        val edge = Math.toRadians(marker.edgeDeg.toDouble())
        val centre = Offset(at.x - sin(edge).toFloat() * radius, at.y + cos(edge).toFloat() * radius)
        // Compose measures arcs from 3 o'clock, clockwise; the edge's angle is from 12 o'clock.
        val start = marker.edgeDeg - 90f - ARC_HALF_DEG
        val box = Size(radius * 2, radius * 2)
        val corner = Offset(centre.x - radius, centre.y - radius)
        // A glow: wide and faint, then narrower and stronger, then the line itself.
        for ((width, alpha) in listOf(16.dp to 0.15f, 9.dp to 0.3f, 3.5.dp to 0.95f)) {
            drawArc(
                color = GOAL.copy(alpha = alpha),
                startAngle = start,
                sweepAngle = ARC_HALF_DEG * 2,
                useCenter = false,
                topLeft = corner,
                size = box,
                style = Stroke(width = width.toPx(), cap = StrokeCap.Round),
            )
        }
        // The tip, pointing out from the arc's middle the exact way to the goal (screen y grows downwards).
        val rad = Math.toRadians(marker.angleDeg.toDouble())
        val outX = sin(rad).toFloat()
        val outY = -cos(rad).toFloat()
        val sideX = -outY
        val sideY = outX
        val tip = 9.dp.toPx()
        val base = 7.dp.toPx()
        val path = Path().apply {
            moveTo(at.x + outX * tip, at.y + outY * tip)
            lineTo(at.x + sideX * base, at.y + sideY * base)
            lineTo(at.x - sideX * base, at.y - sideY * base)
            close()
        }
        drawPath(path, GOAL)
    }
}
