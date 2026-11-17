package com.runz.run

import android.content.Context
import com.runz.chase.SimpleChaseEngine
import com.runz.core.ChaseEngine
import com.runz.core.Leaderboard
import com.runz.core.LocationSource
import com.runz.core.RunRepository
import com.runz.data.InMemoryRunRepository
import com.runz.leaderboard.FakeLeaderboard
import com.runz.location.gpx.GpxPlaybackSource
import com.runz.location.gpx.SampleRoutes
import kotlinx.coroutines.CoroutineScope

/**
 * The wiring: which LocationSource, ChaseEngine, RunRepository and Leaderboard the app uses.
 * When someone's real part is ready, it gets plugged in here. For now these are all fakes,
 * so the app runs without GPS, without a chase design, without a database and without a server.
 */
object RunParts {
    /**
     * A new location source for one run. RunService calls this with its own [context] and a [scope] that ends
     * with the run, which is what GpsLocationSource needs (Anatoli, 17 Nov).
     */
    fun locationSource(@Suppress("UNUSED_PARAMETER") context: Context, scope: CoroutineScope): LocationSource =
        // TODO(Raf, Anatoli): switch to GpsLocationSource(context, scope) after the dry run together.
        GpxPlaybackSource(SampleRoutes.load(), scope)

    /** A new chase for one run. */
    fun chaseEngine(): ChaseEngine =
        // TODO(Denzel): the real chase.
        SimpleChaseEngine()

    /** One for the whole app, so summaries are kept from run to run. */
    fun repository(): RunRepository =
        // TODO(Divs): the real storage.
        InMemoryRunRepository()

    /** The leaderboard on the server. */
    fun leaderboard(): Leaderboard =
        // TODO(Divs): the real leaderboard from the server, once it has an endpoint for it.
        FakeLeaderboard()
}
