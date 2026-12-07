package com.runz.chase

import kotlin.math.abs
import kotlin.math.min

/** One point of a predicted route, [alongM] metres ahead of the runner. */
internal data class PathPoint(val lat: Double, val lon: Double, val alongM: Double)

/** A predicted route. [fromHistory] is true when at least half of it comes from earlier runs, not a random guess. */
internal data class PredictedPath(val points: List<PathPoint>, val fromHistory: Boolean)

/**
 * Guesses where the runner goes next (Denzel's PathPredictor, "order 2"). It learns which way the runner went from
 * each 35 m square (25 m until 7 Dec 2026): from earlier runs, and since 3 Dec 2026 from this run too, stretch by stretch as it's run.
 * With no history (the start of a first run) it guesses: straight on, with a random wobble.
 */
internal class PathPredictor(private val rng: () -> Double, saved: PredictorModel? = null, private val order: Int = 2) {
    private val cells: MutableMap<String, IntArray> = saved?.cells.toCounts()
    private val cells2: MutableMap<String, IntArray> = saved?.cells2.toCounts()
    var runs: Int = saved?.runs ?: 0
        private set
    private var lat0: Double? = saved?.lat0

    fun toModel() = PredictorModel(
        cells = cells.mapValues { it.value.toList() },
        cells2 = cells2.mapValues { it.value.toList() },
        runs = runs,
        lat0 = lat0,
    )

    private fun key(lat: Double, lon: Double, origin: Double): Pair<Long, Long> {
        val dLat = CELL_M / 111320
        val dLon = dLat / StrictMath.cos(ChaseGeo.toRad(origin))
        return StrictMath.floor(lat / dLat).toLong() to StrictMath.floor(lon / dLon).toLong()
    }

    private fun bin(lat1: Double, lon1: Double, lat2: Double, lon2: Double) =
        ChaseGeo.jsRound(ChaseGeo.bearingDeg(lat1, lon1, lat2, lon2) / 45).toInt() % 8

    /**
     * Learns one stretch straight away, without waiting for the run to end (Denzel, 3 Dec 2026): "from the square
     * of [a] the runner went toward [b]". [previous] is the point before [a], for which way the runner arrived.
     */
    fun learnSegment(a: LatLon, b: LatLon, previous: LatLon? = null) {
        if (ChaseGeo.distanceM(a.lat, a.lon, b.lat, b.lon) > 60) return // skip gaps and teleports
        val origin = lat0 ?: a.lat.also { lat0 = it }
        val bin = bin(a.lat, a.lon, b.lat, b.lon)
        val (r, c) = key(a.lat, a.lon, origin)
        val k = "$r,$c"
        cells.getOrPut(k) { IntArray(8) }[bin]++
        // order 2: remember which way the runner arrived too
        if (previous != null && ChaseGeo.distanceM(previous.lat, previous.lon, a.lat, a.lon) <= 60) {
            cells2.getOrPut("$k|${bin(previous.lat, previous.lon, a.lat, a.lon)}") { IntArray(8) }[bin]++
        }
    }

    /** Learns from one whole run at once: every stretch of [track], and one more run counted. */
    fun learn(track: List<LatLon>) {
        if (track.size < 3) return
        if (lat0 == null) lat0 = track[0].lat
        for (i in 0 until track.size - 1) {
            learnSegment(track[i], track[i + 1], if (i > 0) track[i - 1] else null)
        }
        runs++
    }

    /** One more run counted, when its stretches were already learned as they were run ([learnSegment]). */
    fun finishRun() {
        runs++
    }

    /** Counts of past directions around here: the own square counts 1, the 8 squares around it 0.5. */
    private fun bins(lat: Double, lon: Double, table: Map<String, IntArray>, suffix: String, spread: Boolean): DoubleArray {
        val out = DoubleArray(8)
        val origin = lat0 ?: return out
        val (r, c) = key(lat, lon, origin)
        val reach = if (spread) 1 else 0
        for (dr in -reach..reach) {
            for (dc in -reach..reach) {
                val cell = table["${r + dr},${c + dc}$suffix"] ?: continue
                val w = if (dr != 0 || dc != 0) 0.5 else 1.0
                for (b in 0 until 8) out[b] += w * cell[b]
            }
        }
        return out
    }

    private class Step(val fromHistory: Boolean, val heading: Double)

    /** The most common past direction. With a [heading], U-turns (more than 100 degrees) are left out. */
    private fun pick(bins: DoubleArray, heading: Double?, minConf: Double): Step? {
        var total = 0.0
        var best = -1
        var bestW = 0.0
        for (b in 0 until 8) {
            if (bins[b] == 0.0 || (heading != null && abs(ChaseGeo.angleDiff(b * 45.0, heading)) > 100)) continue
            total += bins[b]
            if (bins[b] > bestW) {
                bestW = bins[b]
                best = b
            }
        }
        if (best >= 0 && total >= MIN_SAMPLES) {
            val confidence = (bestW / total) * min(1.0, total / 6)
            if (confidence >= minConf) return Step(fromHistory = true, heading = best * 45.0)
        }
        return null
    }

    /**
     * The next direction. First: what did the runner do here after arriving with this heading? Not enough data:
     * what did they do here at all? Still nothing: keep going (and the caller adds a random wobble).
     */
    private fun next(lat: Double, lon: Double, heading: Double, minConf: Double): Step {
        if (order >= 2) {
            val arrived = ChaseGeo.jsRound(ChaseGeo.norm360(heading) / 45).toInt() % 8
            pick(bins(lat, lon, cells2, "|$arrived", spread = false), null, minConf)?.let { return it }
        }
        return pick(bins(lat, lon, cells, "", spread = true), heading, minConf) ?: Step(fromHistory = false, heading = heading)
    }

    /** The predicted route from the runner's position and heading, [horizonM] long, one point every 20 m. */
    fun predictPath(lat: Double, lon: Double, heading: Double, horizonM: Double, minConf: Double): PredictedPath {
        val points = mutableListOf<PathPoint>()
        var h = heading
        var la = lat
        var lo = lon
        var used = 0
        var along = STEP_M
        while (along <= horizonM) {
            val n = next(la, lo, h, minConf)
            if (n.fromHistory) {
                h = n.heading
                used++
            } else {
                h = ChaseGeo.norm360(h + (rng() - 0.5) * RANDOM_TURN_DEG)
            }
            val p = ChaseGeo.destination(la, lo, h, STEP_M)
            la = p.lat
            lo = p.lon
            points += PathPoint(la, lo, along)
            along += STEP_M
        }
        return PredictedPath(points, fromHistory = points.isNotEmpty() && used.toDouble() / points.size >= 0.5)
    }

    private companion object {
        const val CELL_M = 35.0 // prediction grid size
        const val STEP_M = 40.0 // prediction step length
        const val RANDOM_TURN_DEG = 40.0 // random wobble per step when there is no history
        const val MIN_SAMPLES = 2 // fewer past passes than this around a square is not enough to trust

        fun Map<String, List<Int>>?.toCounts(): MutableMap<String, IntArray> =
            this?.mapValuesTo(mutableMapOf()) { it.value.toIntArray() } ?: mutableMapOf()
    }
}
