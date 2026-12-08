package com.runz.run

import com.runz.core.ChaseOutcome
import com.runz.core.ChaseState
import com.runz.core.RunState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** FR-18, FR-07: which sound and vibration cue each change in the run calls for, and when the beeps come. */
class RunCuesTest {
    private val graceMs = 20_000L
    private val cues = RunCues(graceMs)

    private fun run(
        nearestM: Double? = 150.0,
        activeMs: Long = 0,
        lives: Int = 3,
        supplies: Int = 0,
        frozen: Boolean = false,
        outcome: ChaseOutcome? = null,
        state: RunState = RunState.Running,
        gpsLost: Boolean = false,
    ) = RunSnapshot(
        state = state,
        activeMs = activeMs,
        gpsLost = gpsLost,
        chase = ChaseState(
            zombies = emptyList(),
            nearestM = nearestM,
            caught = false,
            livesLeft = lives,
            frozen = frozen,
            outcome = outcome,
            suppliesCollected = supplies,
            suppliesTotal = 5,
        ),
    )

    private fun closenessAt(nearestM: Double?): Closeness? {
        cues.onSnapshot(run(nearestM), 0)
        return cues.closeness
    }

    @Test
    fun theBeepsGetFasterAsTheNearestZombieComesCloser() {
        assertNull(closenessAt(null))
        assertNull(closenessAt(101.0))
        assertEquals(Closeness.Near, closenessAt(100.0))
        assertEquals(Closeness.Near, closenessAt(60.0))
        assertEquals(Closeness.Close, closenessAt(59.9))
        assertEquals(Closeness.Close, closenessAt(35.0))
        assertEquals(Closeness.Danger, closenessAt(34.9))
        assertEquals(Closeness.Danger, closenessAt(5.0))
        assertEquals(listOf(8_000L, 4_000L, 1_500L), Closeness.entries.map { it.everyMs })
    }

    @Test
    fun oneBeepRightAwayThenOneEachIntervalAndSoonerWhenTheZombieComesCloser() {
        cues.onSnapshot(run(nearestM = 80.0), 0)
        assertEquals(Cue.Beep(Closeness.Near), cues.heartbeat(1_000))
        assertNull(cues.heartbeat(8_999))
        assertEquals(Cue.Beep(Closeness.Near), cues.heartbeat(9_000))

        cues.onSnapshot(run(nearestM = 20.0), 9_500)
        assertNull(cues.heartbeat(10_499))
        assertEquals(Cue.Beep(Closeness.Danger), cues.heartbeat(10_500))
        assertEquals(Cue.Beep(Closeness.Danger), cues.heartbeat(12_000))

        cues.onSnapshot(run(nearestM = 300.0), 12_500)
        assertNull(cues.heartbeat(30_000))
    }

    @Test
    fun noBeepsWhilePausedWithoutGpsFrozenOrOver() {
        for (quiet in listOf(
            run(nearestM = 20.0, state = RunState.Paused),
            run(nearestM = 20.0, gpsLost = true),
            run(nearestM = 20.0, frozen = true),
            run(nearestM = 20.0, state = RunState.Finished),
            RunSnapshot(state = RunState.Running),
        )) {
            cues.onSnapshot(quiet, 0)
            assertNull(quiet.toString(), cues.closeness)
            assertNull(quiet.toString(), cues.heartbeat(100_000))
        }
    }

    @Test
    fun aCatchIsOneCueAndTheBeepsWaitWhileTheZombiesBackOff() {
        cues.onSnapshot(run(nearestM = 20.0, activeMs = 60_000), 0)
        assertEquals(listOf(Cue.Caught(livesLeft = 2)), cues.onSnapshot(run(nearestM = 20.0, activeMs = 61_000, lives = 2), 1_000))
        assertEquals(emptyList<Cue>(), cues.onSnapshot(run(nearestM = 20.0, activeMs = 62_000, lives = 2), 2_000))
        assertNull(cues.closeness)
        assertNull(cues.heartbeat(50_000))

        // The grace period is running time: it waits out a pause.
        cues.onSnapshot(run(nearestM = 20.0, activeMs = 80_999, lives = 2), 200_000)
        assertNull(cues.closeness)
        cues.onSnapshot(run(nearestM = 20.0, activeMs = 81_000, lives = 2), 201_000)
        assertEquals(Closeness.Danger, cues.closeness)
    }

    @Test
    fun theLastCatchGivesOnlyTheLoseCueOnce() {
        cues.onSnapshot(run(nearestM = 20.0, lives = 1), 0)
        val end = run(nearestM = 20.0, lives = 0, outcome = ChaseOutcome.OutOfLives, state = RunState.Finished)
        assertEquals(listOf(Cue.OutOfLives), cues.onSnapshot(end, 1_000))
        assertEquals(emptyList<Cue>(), cues.onSnapshot(end, 2_000))
        assertNull(cues.heartbeat(10_000))
    }

    @Test
    fun reachingTheSafehouseIsOneCue() {
        cues.onSnapshot(run(nearestM = 70.0), 0)
        val end = run(nearestM = 70.0, outcome = ChaseOutcome.Escaped, state = RunState.Finished)
        assertEquals(listOf(Cue.Escaped), cues.onSnapshot(end, 1_000))
        assertEquals(emptyList<Cue>(), cues.onSnapshot(end, 2_000))
    }

    @Test
    fun aRunTheRunnerStopsGivesNoCue() {
        cues.onSnapshot(run(nearestM = 70.0), 0)
        assertEquals(emptyList<Cue>(), cues.onSnapshot(run(nearestM = 70.0, state = RunState.Finished), 1_000))
    }

    @Test
    fun eachSupplyIsOneCue() {
        cues.onSnapshot(run(), 0)
        assertEquals(listOf(Cue.SupplyTaken), cues.onSnapshot(run(supplies = 1), 1_000))
        assertEquals(emptyList<Cue>(), cues.onSnapshot(run(supplies = 1), 2_000))
        assertEquals(listOf(Cue.SupplyTaken), cues.onSnapshot(run(supplies = 2), 3_000))
    }

    @Test
    fun losingTheGpsAndFreezingAreOneCueEach() {
        cues.onSnapshot(run(), 0)
        // The run first hears the signal is gone, then pauses itself.
        assertEquals(emptyList<Cue>(), cues.onSnapshot(run(gpsLost = true), 1_000))
        assertEquals(emptyList<Cue>(), cues.onSnapshot(run(gpsLost = true, state = RunState.Paused), 1_000))
        assertNull(cues.heartbeat(2_999))
        assertEquals(Cue.SignalLost, cues.heartbeat(3_000)) // once it's been gone 2 s
        assertNull(cues.heartbeat(10_000))
        cues.onSnapshot(run(), 11_000)
        assertEquals(listOf(Cue.Frozen), cues.onSnapshot(run(frozen = true), 12_000))
        assertEquals(emptyList<Cue>(), cues.onSnapshot(run(frozen = true), 13_000))
    }

    @Test
    fun aGpsJumpIsntALostSignal() {
        // After a jump the GPS says lost and back at once, so the jump isn't counted as distance.
        cues.onSnapshot(run(), 0)
        cues.onSnapshot(run(gpsLost = true), 1_000)
        cues.onSnapshot(run(gpsLost = true, state = RunState.Paused), 1_000)
        assertEquals(emptyList<Cue>(), cues.onSnapshot(run(), 1_000))
        assertNull(cues.heartbeat(5_000))
    }

    @Test
    fun aCatchComesFirstWhenASupplyIsTakenOnTheSamePosition() {
        // The phone plays one cue at a time, and the first one is the one played.
        cues.onSnapshot(run(), 0)
        assertEquals(Cue.Caught(2), cues.onSnapshot(run(lives = 2, supplies = 1, activeMs = 1_000), 1_000).first())
    }

    @Test
    fun theGpsLostWhileAlreadyPausedGivesNoCue() {
        cues.onSnapshot(run(state = RunState.Paused), 0)
        assertEquals(emptyList<Cue>(), cues.onSnapshot(run(gpsLost = true, state = RunState.Paused), 1_000))
    }

    @Test
    fun aBeepDoesntStepOnAnotherCue() {
        cues.onSnapshot(run(nearestM = 20.0), 0)
        assertEquals(Cue.Beep(Closeness.Danger), cues.heartbeat(0))
        assertEquals(listOf(Cue.SupplyTaken), cues.onSnapshot(run(nearestM = 20.0, supplies = 1), 1_400))
        assertNull(cues.heartbeat(1_500))
        assertEquals(Cue.Beep(Closeness.Danger), cues.heartbeat(2_900))
    }

    @Test
    fun aCatchVibratesLongThenOnceForEachLifeLeft() {
        assertArrayEquals(longArrayOf(0, 600, 250, 120, 250, 120), vibrationFor(Cue.Caught(livesLeft = 2)))
        assertArrayEquals(longArrayOf(0, 600, 250, 120), vibrationFor(Cue.Caught(livesLeft = 1)))
        assertArrayEquals(longArrayOf(0, 90), vibrationFor(Cue.Beep(Closeness.Danger)))
        assertNull(vibrationFor(Cue.SignalLost))
        assertNull(vibrationFor(Cue.Frozen))
    }
}
