package com.runz

import android.app.Application
import com.runz.leaderboard.DisplayNameStore
import com.runz.leaderboard.ScoreSender
import com.runz.run.RunParts
import com.runz.run.RunSession
import com.runz.data.PreferencesConsentStore
import com.runz.privacy.Consent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** The app process. It holds the one RunSession that RunService and the screens share. */
class RunZApplication : Application() {
    /** Lives as long as the app. RunSession saves summaries in it, and ScoreSender sends scores in it. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** The runner's display name, set in the settings. ScoreSender sends a score only when there is one. */
    val displayNames: DisplayNameStore by lazy { DisplayNameStore(this) }
    val consentStore by lazy { PreferencesConsentStore(this) }
    private val runRepository by lazy { RunParts.repository() }
    val session: RunSession by lazy {
        val scores = ScoreSender(RunParts.leaderboard(), displayNames::get, appScope)
        RunSession(
            appScope,
            RunParts.historyRepository(runRepository, consentStore),
            onFinished = scores::send,
            consentStore = consentStore,
        )
    }

    fun updateConsent(consent: Consent) {
        val wasSavingHistory = consentStore.consent.value.saveRunHistory
        appScope.launch {
            consentStore.save(consent)
            if (wasSavingHistory && !consent.saveRunHistory) runRepository.deleteAll()
        }
    }
}
