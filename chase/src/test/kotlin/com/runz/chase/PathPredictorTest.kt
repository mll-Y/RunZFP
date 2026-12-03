package com.runz.chase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The route predictor learns a run stretch by stretch (Denzel, 3 Dec 2026), or a whole track at once. */
class PathPredictorTest {
    /** A track east and then north, one point every 12 m. */
    private val track: List<LatLon> = buildList {
        var at = LatLon(51.4416, 5.4697)
        add(at)
        repeat(20) { at = ChaseGeo.destination(at.lat, at.lon, 90.0, 12.0); add(at) }
        repeat(20) { at = ChaseGeo.destination(at.lat, at.lon, 0.0, 12.0); add(at) }
    }

    @Test
    fun stretchByStretchLearnsTheSameAsTheWholeTrackAtOnce() {
        val atOnce = PathPredictor(mulberry32(1)).apply { learn(track) }
        val asItsRun = PathPredictor(mulberry32(1)).apply {
            for (i in 1 until track.size) learnSegment(track[i - 1], track[i], track.getOrNull(i - 2))
            finishRun()
        }
        assertEquals(atOnce.toModel(), asItsRun.toModel())
        assertEquals(1, asItsRun.runs)
    }

    @Test
    fun aGapOrAJumpIsntLearned() {
        val predictor = PathPredictor(mulberry32(1))
        val far = ChaseGeo.destination(track[0].lat, track[0].lon, 90.0, 61.0)
        predictor.learnSegment(track[0], far)
        assertTrue(predictor.toModel().cells.isEmpty())
    }

    @Test
    fun whatWasLearnedEarlierInTheRunIsUsedLaterInTheSameRun() {
        val predictor = PathPredictor(mulberry32(1))
        // The runner goes east three times along the same street, within one run.
        repeat(3) { for (i in 1..20) predictor.learnSegment(track[i - 1], track[i], track.getOrNull(i - 2)) }

        // Back at the start of that street, heading east: the predicted route follows what was just run.
        val path = predictor.predictPath(track[0].lat, track[0].lon, heading = 90.0, horizonM = 100.0, minConf = 0.4)
        assertTrue(path.fromHistory)
        assertEquals(0, predictor.runs) // still the same run
    }
}
