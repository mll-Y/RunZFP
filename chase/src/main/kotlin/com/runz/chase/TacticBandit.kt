package com.runz.chase

/**
 * Picks how a zombie chases (Denzel's "idea 2": a multi-armed bandit with Thompson sampling). Each tactic has a
 * belief about how often it catches this runner. A zombie draws one value per tactic and uses the highest, so tactics
 * that work get used more, while unproven ones still get tried.
 */
internal class TacticBandit(private val rng: () -> Double, saved: Map<Tactic, TacticStats>? = null) {
    private val stats: MutableMap<Tactic, TacticStats> =
        Tactic.entries.associateWithTo(mutableMapOf()) { saved?.get(it) ?: TacticStats(0, 0) }

    /** Gamma(k) for a whole number k: the sum of k exponential draws. */
    private fun gamma(k: Int): Double {
        var g = 0.0
        repeat(k) { g -= StrictMath.log(1 - rng()) }
        return g
    }

    private fun beta(a: Int, b: Int): Double {
        val x = gamma(a)
        val y = gamma(b)
        return x / (x + y)
    }

    fun choose(options: List<Tactic>): Tactic {
        var best = options[0]
        var bestV = -1.0
        for (t in options) {
            val s = stats.getValue(t)
            val v = beta(1 + s.wins, 1 + s.losses)
            if (v > bestV) {
                bestV = v
                best = t
            }
        }
        return best
    }

    /** [caught]: the chase ended in a catch. False: the runner got away. */
    fun report(tactic: Tactic, caught: Boolean) {
        val s = stats[tactic] ?: return
        var wins = if (caught) s.wins + 1 else s.wins
        var losses = if (caught) s.losses else s.losses + 1
        if (wins + losses > 100) { // halve the counts, so the picker keeps adapting
            wins = ChaseGeo.jsRound(wins / 2.0).toInt()
            losses = ChaseGeo.jsRound(losses / 2.0).toInt()
        }
        stats[tactic] = TacticStats(wins, losses)
    }

    fun toModel(): Map<Tactic, TacticStats> = stats.toMap()
}
