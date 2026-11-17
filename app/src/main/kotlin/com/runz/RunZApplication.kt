package com.runz

import android.app.Application
import com.runz.run.RunParts
import com.runz.run.RunSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The app process. It holds the one RunSession that RunService and the screens share. */
class RunZApplication : Application() {
    /** Lives as long as the app. RunSession saves summaries in it. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val session: RunSession by lazy { RunSession(appScope, RunParts.repository()) }
}
