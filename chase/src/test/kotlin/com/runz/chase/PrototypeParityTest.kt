package com.runz.chase

import com.runz.core.ChaseOutcome
import com.runz.core.ChaseState
import com.runz.core.Difficulty
import com.runz.core.Fix
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs

/**
 * The port against Denzel's prototype. endless-trace.txt is one scripted run (1152 fixes: jogging, standing still,
 * a bad fix, a bike, a GPS glitch, and a slow walk that gets caught three times) played through the JavaScript
 * with seed 7 (made by chase/prototype/parity/make-endless-trace.js). The port plays the same fixes with the same
 * random numbers and must do exactly the same: the same lives, freezes and catches on every fix, and every zombie in
 * the same place (checked every 5th fix).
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
                "Z" -> {
                    val expected = p.drop(1).chunked(3)
                    val zombies = checkNotNull(state).zombies
                    assertEquals("zombie ids, fix $fixes", expected.map { it[0].toInt() }, zombies.map { it.id })
                    expected.zip(zombies).forEach { (e, z) ->
                        val off = maxOf(abs(e[1].toDouble() - z.lat), abs(e[2].toDouble() - z.lon))
                        assert(off < 1e-9) { "zombie ${z.id} is ${off * 111_000} m off at fix $fixes" }
                    }
                }
            }
        }
        // The trace really has the interesting parts in it.
        assertEquals(1152, fixes)
        assertEquals(3, catches)
        assertEquals(19, frozenFixes)
    }
}
