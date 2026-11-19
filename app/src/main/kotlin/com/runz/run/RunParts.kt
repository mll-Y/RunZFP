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
