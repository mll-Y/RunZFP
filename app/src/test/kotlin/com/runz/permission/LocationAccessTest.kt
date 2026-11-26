package com.runz.permission

import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-19: a run starts only with precise location. */
class LocationAccessTest {
    @Test
    fun onlyFineLocationCountsAsPrecise() {
        assertEquals(LocationAccess.Precise, locationAccess(fine = true, coarse = true))
        assertEquals(LocationAccess.Precise, locationAccess(fine = true, coarse = false))
        assertEquals(LocationAccess.ApproximateOnly, locationAccess(fine = false, coarse = true))
        assertEquals(LocationAccess.None, locationAccess(fine = false, coarse = false))
    }

    @Test
    fun startRunsOnlyWithPreciseLocationAndTheLocationSwitchOn() {
        assertEquals(StartStep.Start, startStep(LocationAccess.Precise, locationOn = true))
        assertEquals(StartStep.TurnOnLocation, startStep(LocationAccess.Precise, locationOn = false))
    }

    @Test
    fun withoutPreciseLocationStartFirstExplainsAndAsks() {
        for (on in listOf(true, false)) {
            assertEquals(StartStep.ExplainAndAsk, startStep(LocationAccess.ApproximateOnly, locationOn = on))
            assertEquals(StartStep.ExplainAndAsk, startStep(LocationAccess.None, locationOn = on))
        }
    }

    @Test
    fun androidsAnswerLeadsToTheRunOrToSettings() {
        assertEquals(StartStep.Start, stepAfterAnswer(LocationAccess.Precise, locationOn = true))
        assertEquals(StartStep.TurnOnLocation, stepAfterAnswer(LocationAccess.Precise, locationOn = false))
        assertEquals(StartStep.PreciseInSettings, stepAfterAnswer(LocationAccess.ApproximateOnly, locationOn = true))
        assertEquals(StartStep.AllowInSettings, stepAfterAnswer(LocationAccess.None, locationOn = true))
    }
}
