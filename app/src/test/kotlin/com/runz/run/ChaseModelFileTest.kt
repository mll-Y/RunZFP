package com.runz.run

import com.runz.chase.ChaseModel
import com.runz.chase.PredictorModel
import com.runz.chase.Tactic
import com.runz.chase.TacticStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The file with what the zombies learned, in a temporary folder on the laptop. */
class ChaseModelFileTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val model = ChaseModel(
        PredictorModel(mapOf("1,2" to listOf(0, 1, 0, 0, 0, 0, 0, 0)), emptyMap(), runs = 1, lat0 = 51.44),
        mapOf(Tactic.Intercept to TacticStats(1, 0)),
    )

    @Test
    fun onAFirstRunThereIsNothing() {
        assertNull(ChaseModelFile(File(folder.root, "chase-model.txt")).load())
    }

    @Test
    fun whatIsSavedComesBackOnTheNextRunAndLeavesNoTemporaryFile() {
        val file = File(folder.root, "chase-model.txt")
        ChaseModelFile(file).save(model)
        assertEquals(model, ChaseModelFile(file).load())
        assertFalse(File(folder.root, "chase-model.txt.new").exists())

        val better = model.copy(predictor = model.predictor.copy(runs = 2))
        ChaseModelFile(file).save(better) // the next run replaces it
        assertEquals(better, ChaseModelFile(file).load())
    }

    @Test
    fun aBrokenFileIsTreatedAsNothing() {
        val file = File(folder.root, "chase-model.txt").apply { writeText("not a chase model") }
        assertNull(ChaseModelFile(file).load())
    }
}
