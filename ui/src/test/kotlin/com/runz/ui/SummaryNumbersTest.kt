package com.runz.ui

import com.runz.core.GameMode
import com.runz.core.RunSummary
import com.runz.core.score
import org.junit.Assert.assertEquals
import org.junit.Test

class SummaryNumbersTest {
    private val run = RunSummary(startedAtMs = 0, durationS = 1_800, distanceM = 4_200.0, escaped = false, zombiesEscaped = 2)

    @Test
    fun theScoreIsTheOneTheLeaderboardGets() {
        assertEquals(run.score(GameMode.Endless).toString(), summaryNumbers(run, GameMode.Endless).score)
        assertEquals("1800", summaryNumbers(run, GameMode.Endless).score)
    }

    @Test
    fun thePaceIsMinutesPerKilometreLikeTheServers() {
        // 1800 s over 4.2 km is 428.57 s per km, which the server keeps as 429: 7:09 per km.
        assertEquals("7:09 /km", summaryNumbers(run, GameMode.Endless).pace)
    }

    @Test
    fun aRunWithNoDistanceHasNoPace() {
        val standing = run.copy(distanceM = 0.0)
        assertEquals("-:-- /km", summaryNumbers(standing, GameMode.Endless).pace)
    }

    @Test
    fun paceText() {
        assertEquals("5:00 /km", formatPace(300))
        assertEquals("0:59 /km", formatPace(59))
        assertEquals("12:05 /km", formatPace(725))
        assertEquals("-:-- /km", formatPace(null))
    }

    @Test
    fun aRunThatHardlyMovedShowsNoPace() {
        // About 6 minutes at a desk with 21 m of GPS drift: it used to show "285:00 /km".
        val atADesk = RunSummary(startedAtMs = 0, durationS = 359, distanceM = 21.0, escaped = false, zombiesEscaped = 0)
        assertEquals("-:-- /km", summaryNumbers(atADesk, GameMode.Endless).pace)
    }
}
