package com.runz.chase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChaseModelTextTest {
    private val model = ChaseModel(
        predictor = PredictorModel(
            cells = mapOf("228846,10870" to listOf(0, 3, 1, 0, 0, 0, 0, 0)),
            cells2 = mapOf("228846,10870|2" to listOf(0, 2, 0, 0, 0, 0, 0, 0)),
            runs = 2,
            lat0 = 51.4416,
        ),
        tactics = mapOf(Tactic.Direct to TacticStats(1, 2), Tactic.Learned to TacticStats(4, 7)),
    )

    @Test
    fun whatIsWrittenReadsBackTheSame() {
        assertEquals(model, ChaseModelText.read(ChaseModelText.write(model)))
    }

    @Test
    fun aFirstRunWithNothingLearnedReadsBackToo() {
        val empty = ChaseModel(PredictorModel(emptyMap(), emptyMap(), runs = 0, lat0 = null), emptyMap())
        assertEquals(empty, ChaseModelText.read(ChaseModelText.write(empty)))
    }

    @Test
    fun aBrokenFileGivesNothingSoTheNextChaseStartsFresh() {
        assertNull(ChaseModelText.read(""))
        assertNull(ChaseModelText.read("something else"))
        assertNull(ChaseModelText.read("runz-chase-model 1\ncell 1,2 0 1"))
        assertNull(ChaseModelText.read("runz-chase-model 1\ntactic Sneaky 1 2"))
        assertNull(ChaseModelText.read("runz-chase-model 1\nruns"))
    }
}
