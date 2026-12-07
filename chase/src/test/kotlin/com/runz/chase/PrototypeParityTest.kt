package com.runz.chase

import com.runz.core.ChaseOutcome
import com.runz.core.ChaseState
import com.runz.core.Difficulty
import com.runz.core.Fix
import com.runz.core.GameMode
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs

/**
 * The port against Denzel's prototype. endless-trace.txt is one scripted run (1152 fixes: jogging, standing still,
 * a bad fix, a bike, a GPS glitch, and a slow walk that gets caught three times) played through the JavaScript
 * with seed 7 (made by chase/prototype/parity/make-endless-trace.js). The port plays the same fixes with the same
 * random numbers and must do exactly the same: the same lives, freezes and catches on every fix, and every zombie in
 * the same place (checked every 5th fix).
 *
 * distance-trace.txt and supply-trace.txt (made by chase/prototype/parity/make-goal-traces.js) are a Distance run to
 * the safehouse and a Supply Run that loses its last life after 3 supplies, each heading for the prototype's target.
 * They check the safehouse and the supplies are in the same place too, and the run ends on the same fix.
 */
class PrototypeParityTest {
    @Test
    fun thePortDoesExactlyWhatDenzelsPrototypeDoes() {
        val trace = checkNotNull(javaClass.getResource("endless-trace.txt")).readText()
            .lines().filter { it.isNotBlank() && !it.startsWith("#") }
        val engine = ZombieChaseEngine(qTable = QTable.bundled(), random = mulberry32(7))
        var state: ChaseState? = null
        var fixes = 0
        var catches = 0
        var frozenFixes = 0

        for (line in trace) {
            val p = line.split(' ')
            when (p[0]) {
                "F" -> {
                    val fix = Fix(p[2].toDouble(), p[3].toDouble(), p[4].toFloat(), p[5].toFloat(), p[1].toLong())
                    if (fixes == 0) engine.start(fix, Difficulty.Normal)
                    state = engine.onFix(fix)
                    fixes++
                }
                "S" -> {
                    val s = checkNotNull(state)
                    val at = "fix $fixes"
                    assertEquals("lives, $at", p[1].toInt(), s.livesLeft)
                    assertEquals("frozen, $at", p[2] == "1", s.frozen)
                    assertEquals("over, $at", if (p[3] == "1") ChaseOutcome.OutOfLives else null, s.outcome)
                    assertEquals("zombies, $at", p[4].toInt(), s.zombies.size)
                    assertEquals("caught, $at", p[5] == "1", s.caught)
                    if (s.caught) catches++
                    if (s.frozen) frozenFixes++
                }
                "Z" -> checkZombies(p, checkNotNull(state), fixes)
            }
        }
        // The trace really has the interesting parts in it.
        assertEquals(1152, fixes)
        assertEquals(3, catches)
        assertEquals(19, frozenFixes)
    }

    @Test
    fun aDistanceRunEndsAtTheSafehouseAsInDenzelsPrototype() {
        val end = playGoalTrace("distance-trace.txt", Difficulty.Normal, GameMode.Distance, seed = 26)
        assertEquals(ChaseOutcome.Escaped, end.outcome)
        assertEquals(189, end.fixes)
        assertEquals(2, end.catches)
    }

    @Test
    fun aSupplyRunPlaysAsInDenzelsPrototype() {
        val end = playGoalTrace("supply-trace.txt", Difficulty.Easy, GameMode.SupplyRun, seed = 63)
        assertEquals(ChaseOutcome.OutOfLives, end.outcome)
        assertEquals(889, end.fixes)
        assertEquals(3, end.catches)
        assertEquals(3, end.supplies)
    }

    /** How a goal trace ended. */
    private data class TraceEnd(val fixes: Int, val catches: Int, val outcome: ChaseOutcome?, val supplies: Int)

    /** Plays a trace from make-goal-traces.js and checks every line. */
    private fun playGoalTrace(name: String, difficulty: Difficulty, mode: GameMode, seed: Int): TraceEnd {
        val trace = checkNotNull(javaClass.getResource(name)).readText()
            .lines().filter { it.isNotBlank() && !it.startsWith("#") }
        val engine = ZombieChaseEngine(qTable = QTable.bundled(), random = mulberry32(seed))
        var state: ChaseState? = null
        var fixes = 0
        var catches = 0
        for (line in trace) {
            val p = line.split(' ')
            val at = "fix $fixes"
            when (p[0]) {
                "F" -> {
                    val fix = Fix(p[2].toDouble(), p[3].toDouble(), p[4].toFloat(), p[5].toFloat(), p[1].toLong())
                    if (fixes == 0) engine.start(fix, difficulty, mode)
                    state = engine.onFix(fix)
                    fixes++
                }
                "S" -> {
                    val s = checkNotNull(state)
                    val outcome = when {
                        p[3] == "0" -> null
                        p[4] == "1" -> ChaseOutcome.Escaped
                        else -> ChaseOutcome.OutOfLives
                    }
                    assertEquals("lives, $at", p[1].toInt(), s.livesLeft)
                    assertEquals("frozen, $at", p[2] == "1", s.frozen)
                    assertEquals("outcome, $at", outcome, s.outcome)
                    assertEquals("zombies, $at", p[5].toInt(), s.zombies.size)
                    assertEquals("caught, $at", p[6] == "1", s.caught)
                    assertEquals("supplies, $at", p[7].toInt(), s.suppliesCollected)
                    if (s.caught) catches++
                }
                "T" -> {
                    val target = checkNotNull(state).target
                    if (p[1] == "-") {
                        assertEquals("target, $at", null, target)
                    } else {
                        checkNotNull(target) { "no target at $at" }
                        assertEquals("target, $at", p.drop(3).joinToString(" "), target.name)
                        val off = maxOf(abs(p[1].toDouble() - target.lat), abs(p[2].toDouble() - target.lon))
                        assert(off < 1e-9) { "${target.name} is ${off * 111_000} m off at $at" }
                    }
                }
                "Z" -> checkZombies(p, checkNotNull(state), fixes)
            }
        }
        val last = checkNotNull(state)
        return TraceEnd(fixes, catches, last.outcome, last.suppliesCollected)
    }

    /** A Z line: every zombie's id, and its place within 1e-9 degrees (about 0.1 mm). */
    private fun checkZombies(p: List<String>, state: ChaseState, fixes: Int) {
        val expected = p.drop(1).filter { it.isNotEmpty() }.chunked(3) // "Z " alone: no zombies
        val zombies = state.zombies
        assertEquals("zombie ids, fix $fixes", expected.map { it[0].toInt() }, zombies.map { it.id })
        expected.zip(zombies).forEach { (e, z) ->
            val off = maxOf(abs(e[1].toDouble() - z.lat), abs(e[2].toDouble() - z.lon))
            assert(off < 1e-9) { "zombie ${z.id} is ${off * 111_000} m off at fix $fixes" }
        }
    }
}
