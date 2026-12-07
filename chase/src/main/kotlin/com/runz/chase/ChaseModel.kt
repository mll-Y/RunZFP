package com.runz.chase

/**
 * What the zombies learned about one runner, handed back by [ZombieChaseEngine.end] and given to the next chase
 * (Denzel's saved model). Whether and where it's kept between runs is Denzel's and Ilias's call; the app doesn't keep it.
 */
data class ChaseModel(
    val predictor: PredictorModel,
    val tactics: Map<Tactic, TacticStats>,
)

/**
 * The route predictor's counts: for each 35 m square of the map (25 m until 7 Dec 2026), how often the runner left it in each of 8 directions.
 *
 * @property cells "row,col" to 8 counts (N, NE, E, ...).
 * @property cells2 "row,col|arrivedFrom" to 8 counts: the same, split by the direction the runner came in with.
 * @property lat0 the latitude the squares are measured from, or null before the first run.
 */
data class PredictorModel(
    val cells: Map<String, List<Int>>,
    val cells2: Map<String, List<Int>>,
    val runs: Int,
    val lat0: Double?,
)

/** How the zombies chase (Denzel's tactics). Learned follows the trained Q-table. */
enum class Tactic { Direct, Intercept, Ambush, Learned }

/** How often a tactic caught this runner ([wins]) and how often the runner got away ([losses]). */
data class TacticStats(val wins: Int, val losses: Int)
