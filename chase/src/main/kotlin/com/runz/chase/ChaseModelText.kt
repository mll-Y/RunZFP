package com.runz.chase

/**
 * A [ChaseModel] as plain text, one fact per line, so the app can keep it in a file without a library:
 *
 * ```
 * runz-chase-model 2
 * runs 2
 * lat0 51.4416
 * cell 228846,10870 0 3 1 0 0 0 0 0
 * cell2 228846,10870|2 0 2 0 0 0 0 0 0
 * tactic Intercept 4 7
 * ```
 */
object ChaseModelText {
    /**
     * Version 2 since 7 Dec 2026: the route predictor's squares went from 25 m to 35 m (Denzel), so the squares in a
     * version 1 file are other places. A version 1 file reads as null, and the next chase starts fresh.
     */
    private const val HEADER = "runz-chase-model 2"

    fun write(model: ChaseModel): String = buildString {
        appendLine(HEADER)
        appendLine("runs ${model.predictor.runs}")
        model.predictor.lat0?.let { appendLine("lat0 $it") }
        for ((key, counts) in model.predictor.cells) appendLine("cell $key ${counts.joinToString(" ")}")
        for ((key, counts) in model.predictor.cells2) appendLine("cell2 $key ${counts.joinToString(" ")}")
        for ((tactic, s) in model.tactics) appendLine("tactic ${tactic.name} ${s.wins} ${s.losses}")
    }

    /**
     * A tactic's count. The picker halves its counts once they pass 100, so a much bigger one (or a negative one)
     * means a damaged file. The picker draws that many random numbers each time a zombie starts a chase, so a huge
     * count would hang the app.
     */
    private fun count(text: String): Int = text.toInt().also { require(it in 0..MAX_TACTIC_COUNT) }

    private const val MAX_TACTIC_COUNT = 10_000

    /** Null when the text isn't a chase model, for example a broken file. The next chase then starts fresh. */
    fun read(text: String): ChaseModel? = try {
        val lines = text.lines().filter { it.isNotBlank() }
        require(lines.firstOrNull() == HEADER)
        var runs = 0
        var lat0: Double? = null
        val cells = mutableMapOf<String, List<Int>>()
        val cells2 = mutableMapOf<String, List<Int>>()
        val tactics = mutableMapOf<Tactic, TacticStats>()
        for (line in lines.drop(1)) {
            val parts = line.split(' ')
            when (parts[0]) {
                "runs" -> runs = parts[1].toInt()
                "lat0" -> lat0 = parts[1].toDouble()
                "cell" -> cells[parts[1]] = parts.drop(2).map(String::toInt).also { require(it.size == 8) }
                "cell2" -> cells2[parts[1]] = parts.drop(2).map(String::toInt).also { require(it.size == 8) }
                "tactic" -> tactics[Tactic.valueOf(parts[1])] = TacticStats(count(parts[2]), count(parts[3]))
                else -> throw IllegalArgumentException("unknown line")
            }
        }
        ChaseModel(PredictorModel(cells, cells2, runs, lat0), tactics)
    } catch (e: IllegalArgumentException) {
        null
    } catch (e: IndexOutOfBoundsException) {
        null
    }
}
