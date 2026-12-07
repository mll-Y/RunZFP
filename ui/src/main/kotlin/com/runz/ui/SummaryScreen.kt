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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.runz.core.GameMode
import com.runz.core.RunSummary
import com.runz.core.paceSecondsPerKm
import com.runz.core.score
import com.runz.ui.theme.RunZTheme

/**
 * Where sharing this run's score to the leaderboard is (FR-15). The app works it out; the summary only shows it
 * on its "share run data" button.
 *
 * @property label the button's text.
 * @property canTap false while the score is being sent and once it's sent, so a run is never sent twice.
 */
enum class ShareStatus(val label: String, val canTap: Boolean) {
    /** Not shared yet. A tap sends the score. */
    Ready("share run data", canTap = true),

    /** The runner has no display name yet. A tap opens Settings to set one. */
    NeedsName("set a name to share", canTap = true),

    Sending("sharing…", canTap = false),

    Shared("shared to the leaderboard", canTap = false),

    /** The server couldn't be reached. A tap tries again. */
    Failed("couldn't share, tap to try again", canTap = true),
}

/**
 * @param map the run's route on a map (FR-01), filled in by the app with RunMap from map/. The route is in memory
 *  only and never part of [summary]. Without one (in the preview), the box shows a placeholder.
 * @param mode the game mode the run was played in. The score shown is the one its leaderboard gets.
 * @param onPlayAgain starts a new run in the same game mode, straight from here.
 * @param share what the "share run data" button says: not shared yet, being sent, shared, or couldn't be sent.
 * @param onShareRunData sends this run's score to the leaderboard. Only called while [share] can be tapped.
 * @param scoreboard the board of this run's game mode from Divs's server (FR-15), the same as on Home. Without one
 *  (in the preview), the box shows its placeholder.
 * @param onRetryScoreboard loads the board again after it couldn't be loaded.
 * @param stopped the runner tapped Stop, so the chase didn't end: the heading says "Run Stopped" instead of
 *  "You Survived" or "You Died" (Rafiq, 7 Dec 2026).
 */
@Composable
fun SummaryScreen(
    summary: RunSummary,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    onPlayAgain: () -> Unit = {},
    onShareRunData: () -> Unit = {},
    map: (@Composable (Modifier) -> Unit)? = null,
    mode: GameMode = summary.gameMode,
    share: ShareStatus = ShareStatus.Ready,
    scoreboard: Scoreboard? = null,
    onRetryScoreboard: () -> Unit = {},
    stopped: Boolean = false,
) {
    val screenBackground = Color(0xFFC4C4C4)
    val cardBackground = Color(0xFFD9D9D9)
    val winGreen = Color(0xFF689F38)
    val loseRed = Color(0xFFD32F2F)
    val stoppedGrey = Color(0xFF424242)
    val (heading, headingColor) = when {
        stopped -> "Run Stopped" to stoppedGrey
        summary.escaped -> "You Survived" to winGreen
        else -> "You Died" to loseRed
    }
    val menuButtonRed = Color(0xFF961E14)
    val borderColor = Color.Black

    val numbers = summaryNumbers(summary, mode)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(screenBackground)
            .border(1.dp, borderColor),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Top Map Summary
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(Color(0xFF2B3541))
                .border(2.dp, borderColor),
            contentAlignment = Alignment.Center
        ) {
            if (map != null) {
                map(Modifier.fillMaxSize())
            } else {
                Text(
                    text = "Route Map Placeholder",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.LightGray
                )
            }
        }

        // Main Content Section
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 2. Outcome Header ("You Survived" / "You Died" / "Run Stopped") & Score
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = heading,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    color = headingColor,
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color.Black,
                            offset = Offset(1.5f, 1.5f),
                            blurRadius = 8f
                        )
                    )
                )
                Text(
                    text = "Your score: ${numbers.score}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    color = Color.Black
                )
            }

            // 3. Stats Box (Distance, Duration, Average Pace)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBackground)
                    .border(1.dp, borderColor)
                    .padding(vertical = 20.dp, horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        StatItem(
                            value = formatDistance(summary.distanceM),
                            label = "Distance traveled"
                        )
                        StatItem(
                            value = formatDuration(summary.durationS),
                            label = "Run Duration"
                        )
                    }

                    StatItem(
                        value = numbers.pace,
                        label = "average pace"
                    )
                }
            }

            // 4. "share run data" Compact Button
            Box(
                modifier = Modifier
                    .background(cardBackground)
                    .border(1.dp, Color.DarkGray)
                    .clickable(enabled = share.canTap) { onShareRunData() }
                    .padding(horizontal = 20.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = share.label,
                    fontSize = 15.sp,
                    color = Color.Black
                )
            }

            // 5. The scoreboard of this run's game mode, the same one as on Home (dark, like there)
            if (scoreboard != null) Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(Color(0xFF151515))
                    .border(1.dp, borderColor)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = scoreboardTitle(mode),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                ScoreMeaning(mode)
                ScoreboardContent(
                    scoreboard = scoreboard,
                    onRetry = onRetryScoreboard,
                    modifier = Modifier.padding(top = 4.dp),
                    mode = mode,
                )
            } else Box( // Scoreboard Wireframe Placeholder Box with X lines, for the preview
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(160.dp)
                    .background(cardBackground),
                contentAlignment = Alignment.BottomCenter
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawLine(
                        color = Color.Black,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = Color.Black,
                        start = Offset(size.width, 0f),
                        end = Offset(0f, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                Text(
                    text = "scoreboard",
                    fontSize = 14.sp,
                    color = Color.Black,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            // 6. Bottom Action Buttons ("play again" & "Back to menu")
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // "play again" rounded pill bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(30.dp)
                        .background(cardBackground, RoundedCornerShape(6.dp))
                        .border(1.dp, borderColor, RoundedCornerShape(6.dp))
                        .clickable { onPlayAgain() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "play again",
                        fontSize = 16.sp,
                        color = Color.Black
                    )
                }

                // "Back to menu" large red button
                Button(
                    onClick = onDone,
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .height(52.dp)
                        .border(1.dp, Color.White, RoundedCornerShape(10.dp)),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = menuButtonRed)
                ) {
                    Text(
                        text = "Back to menu",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * The summary's score and pace. Both come from core, so they match what the leaderboard and the server get:
 * the score is [RunSummary.score] for [mode], and the pace is core's seconds per kilometre.
 */
internal fun summaryNumbers(summary: RunSummary, mode: GameMode): SummaryNumbers =
    SummaryNumbers(score = summary.score(mode).toString(), pace = formatPace(summary.paceSecondsPerKm))

internal data class SummaryNumbers(val score: String, val pace: String)

@Composable
private fun StatItem(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.Black
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun SummaryScreenPreview() {
    RunZTheme {
        SummaryScreen(
            summary = RunSummary(
                startedAtMs = 0,
                durationS = 299,
                distanceM = 897.0,
                escaped = true,
                zombiesEscaped = 3
            ),
            onDone = {}
        )
    }
}
