package com.runz.leaderboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.runz.core.GameMode
import com.runz.core.Leaderboard
import com.runz.core.LeaderboardEntry
import com.runz.run.RunParts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the leaderboard screen shows. Each state says which game mode's board it is, for the screen's tabs. */
sealed interface LeaderboardState {
    val mode: GameMode

    data class Loading(override val mode: GameMode) : LeaderboardState
    data class Loaded(override val mode: GameMode, val entries: List<LeaderboardEntry>) : LeaderboardState

    /** The leaderboard couldn't be loaded, for example without the VPN. The screen can offer to try again. */
    data class Failed(override val mode: GameMode) : LeaderboardState
}

/**
 * What the leaderboard screen talks to (FR-15). There is one board per game mode, so the screen's tabs are
 * game modes; the MVP has one, endless. Which [Leaderboard] it uses (a fake for now) is in RunParts.
 */
class LeaderboardViewModel(private val leaderboard: Leaderboard = RunParts.leaderboard()) : ViewModel() {
    private val _state = MutableStateFlow<LeaderboardState>(LeaderboardState.Loading(FIRST_MODE))
    val state: StateFlow<LeaderboardState> = _state.asStateFlow()

    private var loading: Job? = null

    init {
        show(FIRST_MODE)
    }

    /** Loads [mode]'s board. Also what "try again" calls. Only the latest load is shown. */
    fun show(mode: GameMode) {
        loading?.cancel()
        _state.value = LeaderboardState.Loading(mode)
        loading = viewModelScope.launch {
            _state.value = try {
                LeaderboardState.Loaded(mode, leaderboard.top(mode, LIMIT))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LeaderboardState.Failed(mode)
            }
        }
    }

    companion object {
        val FIRST_MODE = GameMode.Endless
        const val LIMIT = 10
    }
}
