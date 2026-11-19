package com.runz.leaderboard

import com.runz.core.GameMode
import com.runz.core.Leaderboard
import com.runz.core.RunSummary
import com.runz.core.score
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Sends a finished run's score to the leaderboard (FR-15). RunSession calls [send] when a run ends.
 *
 * Only when the runner has set a display name: setting it is their consent to be on the leaderboard
 * (Rafiq, 17 Nov 2026). A send that fails, for example without the VPN, is dropped: it must never crash the app
 * or change the run. Still open: whether a score that couldn't be sent is tried again later.
 *
 * @param displayName the runner's display name, or null when they haven't set one.
 * @param scope lives as long as the app, so a send isn't cut off when the run's service ends.
 */
class ScoreSender(
    private val leaderboard: Leaderboard,
    private val displayName: () -> String?,
    private val scope: CoroutineScope,
    private val mode: GameMode = GameMode.Endless,
) {
    fun send(summary: RunSummary) {
        val name = displayName()?.takeIf { it.isNotBlank() } ?: return
        val score = summary.score(mode)
        scope.launch {
            try {
                leaderboard.submit(name, score, mode)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Not sent. The run and its summary are unaffected.
            }
        }
    }
}
