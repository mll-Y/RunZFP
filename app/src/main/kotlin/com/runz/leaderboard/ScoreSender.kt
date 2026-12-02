package com.runz.leaderboard

import com.runz.core.Leaderboard
import com.runz.core.RunSummary
import com.runz.core.score
import com.runz.ui.ShareStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Sends a finished run's score to the leaderboard (FR-15), when the runner taps "share run data" on the summary
 * (Rafiq, 2 Dec 2026). Until then every run's score was sent by itself when the run ended.
 *
 * Only when the runner has set a display name: setting it is how they agree to be on the leaderboard
 * (Rafiq, 17 Nov 2026). Each run is sent once: a second tap while it's being sent, or after it was sent, does
 * nothing. A send that fails, for example without internet, never crashes the app or changes the run, and the
 * runner can tap again to retry.
 *
 * @param displayName the runner's display name, or null when they haven't set one.
 * @param scope lives as long as the app, so a send isn't cut off when the runner leaves the summary.
 */
class ScoreSender(
    private val leaderboard: Leaderboard,
    private val displayName: () -> String?,
    private val scope: CoroutineScope,
) {
    /** The run that was shared last, by its ID, and how far that is. */
    data class Share(val runId: String, val status: ShareStatus)

    private val _latest = MutableStateFlow<Share?>(null)

    /** The last run the runner shared, or null when none was yet. [shareStatus] reads it for the summary. */
    val latest: StateFlow<Share?> = _latest.asStateFlow()

    /** Sends [summary]'s score. Returns false when nothing is sent: no display name, or this run is sent already. */
    fun share(summary: RunSummary): Boolean {
        val name = displayName()?.takeIf { it.isNotBlank() } ?: return false
        val before = _latest.value
        if (before?.runId == summary.runId && before.status != ShareStatus.Failed) return false
        _latest.value = Share(summary.runId, ShareStatus.Sending)
        val mode = summary.gameMode
        val score = summary.score(mode)
        scope.launch {
            val status = try {
                leaderboard.submit(name, score, mode)
                ShareStatus.Shared
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ShareStatus.Failed // not sent: the run and its summary are unaffected
            }
            // Only while this run is still the latest one shared: a newer run's status isn't overwritten.
            _latest.update { if (it?.runId == summary.runId) Share(summary.runId, status) else it }
        }
        return true
    }
}

/**
 * What the summary's "share run data" button shows for [summary]: how far sharing it is ([latest], from
 * [ScoreSender.latest]), or that a display name is needed first.
 */
fun shareStatus(summary: RunSummary, displayName: String?, latest: ScoreSender.Share?): ShareStatus {
    val status = latest?.takeIf { it.runId == summary.runId }?.status
    return when {
        status == ShareStatus.Sending || status == ShareStatus.Shared -> status
        displayName.isNullOrBlank() -> ShareStatus.NeedsName
        status == ShareStatus.Failed -> ShareStatus.Failed
        else -> ShareStatus.Ready
    }
}
