package com.runz.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** The runner's blue, as on the map. */
private val BLUE = Color(0xFF1E6FD9)

/** Light, so the button stands out on the dark map. */
private val BUTTON = Color(0xFFF2F2F2)

/**
 * The button in the map's corner once the runner moved the map (Rafiq, 8 Dec 2026). During a run it brings the map
 * back to the runner (a target sign); on the summary it shows the whole route again (four corners). One tap, so the
 * way back takes no more than a glance (NFR-07).
 */
@Composable
internal fun MapBackButton(home: MapCamera.Home, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = if (home == MapCamera.Home.Runner) "Back to you" else "Show the whole route"
    Box(
        modifier = modifier
            .size(48.dp)
            .shadow(4.dp, CircleShape)
            .background(BUTTON, CircleShape)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(24.dp)) {
            val stroke = 2.dp.toPx()
            val middle = Offset(size.width / 2, size.height / 2)
            if (home == MapCamera.Home.Runner) {
                // A target: a ring with a dot in the middle and four short lines out.
                val ring = size.width * 0.3f
                drawCircle(BLUE, radius = ring, center = middle, style = Stroke(stroke))
                drawCircle(BLUE, radius = size.width * 0.12f, center = middle)
                val outer = size.width * 0.48f
                for ((x, y) in listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f)) {
                    drawLine(
                        BLUE,
                        start = Offset(middle.x + x * ring, middle.y + y * ring),
                        end = Offset(middle.x + x * outer, middle.y + y * outer),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            } else {
                // Four corners, as around a picture.
                val near = size.width * 0.12f
                val far = size.width * 0.88f
                val arm = size.width * 0.28f
                for ((cx, dx) in listOf(near to 1f, far to -1f)) {
                    for ((cy, dy) in listOf(near to 1f, far to -1f)) {
                        val corner = Offset(cx, cy)
                        drawLine(BLUE, corner, Offset(cx + dx * arm, cy), stroke, StrokeCap.Round)
                        drawLine(BLUE, corner, Offset(cx, cy + dy * arm), stroke, StrokeCap.Round)
                    }
                }
            }
        }
    }
}
