package com.runz

import android.app.Application
import com.runz.leaderboard.DisplayNameStore
import com.runz.leaderboard.ScoreSender
import com.runz.run.RunParts
import com.runz.run.RunSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The app process. It holds the one RunSession that RunService and the screens share. */
class RunZApplication : Application() {
    /** Lives as long as the app. RunSession saves summaries in it, and ScoreSender sends scores in it. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** The runner's display name, set in the settings. ScoreSender sends a score only when there is one. */
    val displayNames: DisplayNameStore by lazy { DisplayNameStore(this) }

    val session: RunSession by lazy {
        val scores = ScoreSender(RunParts.leaderboard(), displayNames::get, appScope)
        RunSession(appScope, RunParts.repository(), onFinished = scores::send)
    }
}
