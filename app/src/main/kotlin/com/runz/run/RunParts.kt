package com.runz.run

import android.content.Context
import com.runz.chase.ZombieChaseEngine
import com.runz.core.ChaseEngine
import com.runz.core.Leaderboard
import com.runz.core.LocationSource
import com.runz.core.RunRepository
import com.runz.data.HttpLeaderboard
import com.runz.data.HttpRunRepository
import com.runz.location.gps.GpsLocationSource
import com.runz.privacy.ConsentStore
import kotlinx.coroutines.CoroutineScope
import java.io.File
import kotlin.concurrent.thread

/**
 * The wiring: which LocationSource, ChaseEngine, RunRepository and Leaderboard the app uses.
 * When someone's real part is ready, it gets plugged in here. The GPS (Anatoli) and the chase (Denzel's endless mode)
 * are the real ones. Storage and the leaderboard talk to Divs's server (Ilias's code in data/).
 */
object RunParts {
    /**
     * A new location source for one run. RunService calls this with its own [context] and a [scope] that ends
     * with the run, which is what GpsLocationSource needs (Anatoli, 17 Nov).
     */
    fun locationSource(context: Context, scope: CoroutineScope): LocationSource = GpsLocationSource(context, scope)

    /**
     * A new chase for one run: Denzel's endless mode. It starts from what the zombies learned on earlier runs,
     * learns this run's way as it's run, and when the run ends it hands back what it learned, which is kept on the
     * phone for the next run.
     */
    fun chaseEngine(context: Context): ChaseEngine {
        val learned = ChaseModelFile(File(context.filesDir, "chase-model.txt"))
        return ZombieChaseEngine(model = learned.load(), onEnd = { model -> thread(name = "save-chase-model") { learned.save(model) } })
    }

    /**
     * One for the whole app, so summaries are kept from run to run. [userRef] is this install's own reference on
     * the server (InstallRef in data/): RunZApplication has the one the whole app uses.
     */
    fun repository(userRef: () -> String): RunRepository = HttpRunRepository(userRef)

    /** The leaderboard on Divs's server. RunZApplication keeps the one the whole app uses. */
    fun leaderboard(userRef: () -> String): Leaderboard = HttpLeaderboard(userRef)

    /** Wrap summary reads and saves in the runner's history choice. */
    fun historyRepository(repository: RunRepository, consentStore: ConsentStore): RunRepository =
        ConsentAwareRunRepository(repository, consentStore)
}
