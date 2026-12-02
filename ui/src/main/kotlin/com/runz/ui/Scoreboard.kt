package com.runz.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.runz.core.GameMode
import com.runz.core.LeaderboardEntry
import com.runz.ui.theme.RunZTheme

/**
 * What the Scoreboard on Home shows (FR-15): a game mode's board from Divs's server, best first.
 * The app makes it from LeaderboardViewModel's state, so ui/ doesn't talk to the server itself.
 */
sealed interface Scoreboard {
    data object Loading : Scoreboard

    /**
     * The board in the server's order. Only nicknames and scores, never a route (Ellia's rules).
     * @property yourName the runner's own nickname, to mark their line, or null when they haven't set one.
     */
    data class Board(val entries: List<LeaderboardEntry>, val yourName: String?) : Scoreboard

    /** The server couldn't be reached, for example without internet. */
    data object Unavailable : Scoreboard
}

/**
 * The heading over a board: which game mode's board it is. Each game mode has its own board, with its own kind of
 * score, so the board says which one it shows (Rafiq, 2 Dec 2026).
 */
internal fun scoreboardTitle(mode: GameMode?): String =
    if (mode == null) "Scoreboard" else "Scoreboard · ${gamemodeName(mode)}"

/** What a score on [mode]'s board counts, as core's `RunSummary.score` works it out. */
internal fun scoreMeaning(mode: GameMode): String = when (mode) {
    GameMode.Endless -> "seconds survived"
    GameMode.Distance, GameMode.SupplyRun -> "metres run"
}

/** A score with its unit: "358 s" on the endless board, "21 m" on the others. Without a game mode, the number. */
internal fun scoreText(score: Long, mode: GameMode?): String = when (mode) {
    null -> score.toString()
    GameMode.Endless -> "$score s"
    GameMode.Distance, GameMode.SupplyRun -> "$score m"
}

/** The line under the heading that says what this board's scores count. */
@Composable
internal fun ScoreMeaning(mode: GameMode, modifier: Modifier = Modifier) {
    Text("Scores are ${scoreMeaning(mode)}", modifier, fontSize = 12.sp, color = Color.Gray)
}

/**
 * The scoreboard's content, on a dark background: inside Home's Scoreboard box and the summary's. Placeholder
 * styling. TODO(Berk): your design for the board.
 *
 * @param mode the game mode the board is for. Each score then shows with its unit.
 */
@Composable
internal fun ScoreboardContent(
    scoreboard: Scoreboard,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    mode: GameMode? = null,
) {
    when (scoreboard) {
        Scoreboard.Loading -> Note("Loading the scoreboard…", modifier)
        Scoreboard.Unavailable -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Note("Couldn't load the scoreboard. Check your internet connection.")
            TextButton(onClick = onRetry) { Text("Try again") }
        }
        is Scoreboard.Board -> if (scoreboard.entries.isEmpty()) {
            Note("No scores yet. Set a nickname in Settings, then share a run from its summary.", modifier)
        } else {
            Column(
                modifier = modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                scoreboard.entries.forEach { entry ->
                    ScoreLine(entry, isYou = entry.displayName == scoreboard.yourName, mode = mode)
                }
            }
        }
    }
}

@Composable
private fun ScoreLine(entry: LeaderboardEntry, isYou: Boolean, mode: GameMode?) {
    val color = if (isYou) Color(0xFFE53935) else Color.White
    val weight = if (isYou) FontWeight.Bold else FontWeight.Normal
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${entry.rank}.", Modifier.width(36.dp), color = color, fontWeight = weight)
        Text(
            if (isYou) "${entry.displayName} (you)" else entry.displayName,
            Modifier.weight(1f),
            color = color,
            fontWeight = weight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(scoreText(entry.score, mode), color = color, fontWeight = weight)
    }
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
}

@Preview(showBackground = true, backgroundColor = 0xFF151515)
@Composable
private fun ScoreboardPreview() {
    RunZTheme {
        ScoreboardContent(
            scoreboard = Scoreboard.Board(
                entries = listOf(
                    LeaderboardEntry(1, "swift-otter-42", 1_800),
                    LeaderboardEntry(2, "swift otter", 900),
                    LeaderboardEntry(3, "SlowAndSteady", 640),
                ),
                yourName = "swift otter",
            ),
            onRetry = {},
            mode = GameMode.Endless,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF151515)
@Composable
private fun ScoreboardUnavailablePreview() {
    RunZTheme { ScoreboardContent(scoreboard = Scoreboard.Unavailable, onRetry = {}) }
}
