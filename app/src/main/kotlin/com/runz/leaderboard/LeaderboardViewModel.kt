package com.runz.leaderboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.runz.core.Leaderboard
import com.runz.core.LeaderboardEntry
import com.runz.core.Score
import com.runz.run.RunParts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the leaderboard screen shows. Each state says which [score] it's ranked by, for the screen's tabs. */
sealed interface LeaderboardState {
    val score: Score

    data class Loading(override val score: Score) : LeaderboardState
    data class Loaded(override val score: Score, val entries: List<LeaderboardEntry>) : LeaderboardState

    /** The leaderboard couldn't be loaded, for example without the VPN. The screen can offer to try again. */
    data class Failed(override val score: Score) : LeaderboardState
}

/**
 * What the leaderboard screen talks to (FR-15). It opens ranked by time survived, Rafiq's guess for endless
 * survival. Which [Leaderboard] it uses (a fake for now) is in RunParts.
 */
class LeaderboardViewModel(private val leaderboard: Leaderboard = RunParts.leaderboard()) : ViewModel() {
    private val _state = MutableStateFlow<LeaderboardState>(LeaderboardState.Loading(FIRST_SCORE))
    val state: StateFlow<LeaderboardState> = _state.asStateFlow()

    private var loading: Job? = null

    init {
        show(FIRST_SCORE)
    }

    /** Loads the leaderboard ranked by [score]. Also what "try again" calls. Only the latest [score] is shown. */
    fun show(score: Score) {
        loading?.cancel()
        _state.value = LeaderboardState.Loading(score)
        loading = viewModelScope.launch {
            _state.value = try {
                LeaderboardState.Loaded(score, leaderboard.top(score, LIMIT))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LeaderboardState.Failed(score)
            }
        }
    }

    companion object {
        val FIRST_SCORE = Score.TimeSurvived
        const val LIMIT = 10
    }
}
