package com.runz.run

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.runz.RunZApplication
import com.runz.core.RunState
import com.runz.core.GameMode
import com.runz.privacy.Consent
import com.runz.privacy.canStartRun
import com.runz.service.RunService
import kotlinx.coroutines.flow.StateFlow

/**
 * What the screens talk to. It holds no run itself: each run lives in RunService and is shown through the
 * app's RunSession, so the run goes on when the screen is closed (NFR-04).
 * Which parts a run uses (fakes for now) is in RunParts.
 */
class RunViewModel(application: Application) : AndroidViewModel(application) {
    private val session = (application as RunZApplication).session

    val snapshot: StateFlow<RunSnapshot> = session.snapshot
    val consent: StateFlow<Consent> = (application as RunZApplication).consentStore.consent

    fun updateConsent(consent: Consent) {
        (getApplication<RunZApplication>()).updateConsent(consent)
    }

    /** Call only after the location check (FR-19): RunService can't start without precise location. */
    fun start(gameMode: GameMode = GameMode.Endless, difficulty: com.runz.core.Difficulty = com.runz.core.Difficulty.Normal) {
        if (consent.value.onboardingComplete && consent.value.canStartRun && session.snapshot.value.state == RunState.Idle) {
            RunService.start(getApplication(), gameMode, difficulty)
        }
    }

    /**
     * "play again" on the summary: a new run in the place of the finished one, without going through Home.
     * Like [start], call it only after the location check (FR-19).
     */
    fun playAgain(gameMode: GameMode, difficulty: com.runz.core.Difficulty) {
        val allowed = consent.value.onboardingComplete && consent.value.canStartRun
        if (allowed && session.snapshot.value.state == RunState.Finished) {
            RunService.start(getApplication(), gameMode, difficulty)
        }
    }

    fun pause() { session.pause() }
    fun resume() { session.resume() }
    fun stop() { session.stop() }
    fun reset() { session.reset() }
}
