package com.runz.run

import android.content.Context
import com.runz.chase.ZombieChaseEngine
import com.runz.core.ChaseEngine
import com.runz.core.Leaderboard
import com.runz.core.LocationSource
import com.runz.core.RunRepository
import com.runz.data.InMemoryRunRepository
import com.runz.leaderboard.FakeLeaderboard
import com.runz.location.gps.GpsLocationSource
import kotlinx.coroutines.CoroutineScope
import java.io.File
import kotlin.concurrent.thread

/**
 * The wiring: which LocationSource, ChaseEngine, RunRepository and Leaderboard the app uses.
 * When someone's real part is ready, it gets plugged in here. The GPS (Anatoli) and the chase (Denzel's endless mode)
 * are the real ones. Storage and the leaderboard are still fakes, so the app runs without the server.
 */
object RunParts {
    /**
     * A new location source for one run. RunService calls this with its own [context] and a [scope] that ends
     * with the run, which is what GpsLocationSource needs (Anatoli, 17 Nov).
     */
    fun locationSource(context: Context, scope: CoroutineScope): LocationSource = GpsLocationSource(context, scope)

    /**
     * A new chase for one run: Denzel's endless mode. It starts from what the zombies learned on earlier runs,
     * and when the run ends it hands back what it learned, which is kept on the phone for the next run.
     */
    fun chaseEngine(context: Context): ChaseEngine {
        val learned = ChaseModelFile(File(context.filesDir, "chase-model.txt"))
        return ZombieChaseEngine(model = learned.load(), onEnd = { model -> thread(name = "save-chase-model") { learned.save(model) } })
    }

    /** One for the whole app, so summaries are kept from run to run. */
    fun repository(): RunRepository =
        // TODO(Divs): the real storage.
        InMemoryRunRepository()

    /**
     * One for the whole app, so the leaderboard screen shows the scores sent at the end of a run.
     * TODO(Ilias): the real one, talking to Divs's server's /api/v1/leaderboard (it's up since 19 Nov).
     */
    fun leaderboard(): Leaderboard = fakeLeaderboard

    private val fakeLeaderboard by lazy { FakeLeaderboard() }

    /**
     * The name the runner shows on the leaderboard, or null when they haven't set one. Then no score is sent:
     * setting it is the runner's consent to be on the leaderboard (Rafiq, 17 Nov 2026).
     * TODO(Berk): the name the runner sets on your screen, kept on the phone.
     */
    fun displayName(): String? = null
}
