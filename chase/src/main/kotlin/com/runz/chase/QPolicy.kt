package com.runz.chase

import kotlin.math.min

/**
 * Denzel's trained Q-table (made by chase/prototype/zombie-ai-js/train-rl.js): one row per situation, one value per
 * way of aiming. 160 rows of 5.
 */
class QTable internal constructor(internal val rows: List<DoubleArray>) {
    companion object {
        /** Reads the table from its JSON file: a list of lists of numbers. */
        fun parse(json: String): QTable = QTable(
            Regex("""\[([^\[\]]*)]""").findAll(json)
                .map { row -> row.groupValues[1].split(',').map { it.trim().toDouble() }.toDoubleArray() }
                .toList(),
        )

        /** The table that comes with the app: a copy of the prototype's qtable.json. */
        fun bundled(): QTable = parse(
            checkNotNull(QTable::class.java.getResource("qtable.json")) { "qtable.json is missing" }.readText(),
        )
    }
}

/**
 * The "learned" tactic (Denzel's "idea 3": tabular Q-learning). The situation is how far away the runner is, which
 * way they run compared with the line from the zombie, and how fast. The table says how far left or right of the
 * runner to aim.
 */
internal class QPolicy(private val q: QTable) {
    /** The best way to aim in [state]. A tie (a situation never trained) aims straight at the runner. */
    private fun best(state: Int): Int {
        val row = q.rows[state]
        var best = 2
        for (a in row.indices) if (row[a] > row[best]) best = a
        return best
    }

    /** The point the zombie should walk toward. */
    fun aim(zombie: ZombieAgent, runner: Runner, distM: Double): LatLon {
        val heading = runner.heading ?: return LatLon(runner.lat, runner.lon)
        val los = ChaseGeo.bearingDeg(zombie.lat, zombie.lon, runner.lat, runner.lon)
        val a = best(rlState(distM, heading, los, runner.speedKmH))
        return ChaseGeo.destination(zombie.lat, zombie.lon, ChaseGeo.norm360(los + ACTIONS_DEG[a]), min(distM, 50.0))
    }

    companion object {
        private val DIST_BINS = doubleArrayOf(25.0, 50.0, 100.0, 200.0)
        private const val ANGLE_BINS = 8
        private val SPEED_BINS_KMH = doubleArrayOf(7.0, 10.0, 12.0)
        private val ACTIONS_DEG = doubleArrayOf(-60.0, -30.0, 0.0, 30.0, 60.0)

        /** The row of the table for a situation. */
        fun rlState(distM: Double, runnerHeadingDeg: Double, losDeg: Double, runnerKmH: Double): Int {
            var d = 0
            var sp = 0
            while (d < DIST_BINS.size && distM > DIST_BINS[d]) d++
            while (sp < SPEED_BINS_KMH.size && runnerKmH > SPEED_BINS_KMH[sp]) sp++
            val a = ChaseGeo.jsRound(ChaseGeo.norm360(runnerHeadingDeg - losDeg) / 45).toInt() % ANGLE_BINS
            return (d * ANGLE_BINS + a) * (SPEED_BINS_KMH.size + 1) + sp
        }
    }
}
