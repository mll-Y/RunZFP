package com.runz.leaderboard

import com.runz.core.Score
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FakeLeaderboardTest {
    private val leaderboard = FakeLeaderboard()

    @Test
    fun timeSurvivedPutsTheLongestTimeFirst() = runTest {
        val top = leaderboard.top(Score.TimeSurvived, 10)
        assertEquals(listOf("SlowAndSteady", "NightOwl", "ZombieDodger", "Sprinter22", "Rookie"), top.map { it.nickname })
    }

    @Test
    fun escapedPutsTheEscapedRunsFirstThenTheLongestTime() = runTest {
        val top = leaderboard.top(Score.Escaped, 10)
        assertEquals(listOf("NightOwl", "ZombieDodger", "SlowAndSteady", "Sprinter22", "Rookie"), top.map { it.nickname })
    }

    @Test
    fun distancePutsTheLongestDistanceFirst() = runTest {
        val top = leaderboard.top(Score.Distance, 10)
        assertEquals(listOf("NightOwl", "SlowAndSteady", "Sprinter22", "ZombieDodger", "Rookie"), top.map { it.nickname })
    }

    @Test
    fun givesNoMoreThanTheLimit() = runTest {
        assertEquals(listOf("SlowAndSteady", "NightOwl"), leaderboard.top(Score.TimeSurvived, 2).map { it.nickname })
    }
}
