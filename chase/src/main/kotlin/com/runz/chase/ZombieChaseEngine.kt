package com.runz.chase

import com.runz.core.ChaseEngine
import com.runz.core.ChaseOutcome
import com.runz.core.ChaseState
import com.runz.core.Difficulty
import com.runz.core.Fix
import com.runz.core.GameMode
import com.runz.core.ChaseTarget
import com.runz.core.Zombie
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * The real chase: Denzel's endless mode, ported from his prototype (chase/prototype/zombie-ai-js/runz-chase-engine.js,
 * ChaseManager). All of it runs on the phone (FR-08).
 *
 * - Zombies: Idle (shambling toward the runner), Aggro (chasing), Search (lost the runner), Retreat (after a catch).
 * - More zombies over time (FR-09, FR-10), each from a different side: an opening wave of one more than the start
 *   number, 50 to 120 m away, then more by the clock. Endless: three at the start, then one more every 30 s from
 *   1 minute, with no limit.
 * - Faster the farther away (FR-04), capped at 16 km/h, plus up to +3 km/h over 30 minutes in endless.
 * - A catch (FR-07, NFR-09): inside a 20 to 35 m zone (2.5 x the GPS accuracy) on 2 fixes in a row. It costs a life
 *   and gives a grace period (60 s in endless) while the zombies back off. After 3 catches the chase is over.
 *   A runner who has stood still long enough for the zombies to hold back is never caught: the catch zone can be as
 *   wide as the distance they hold at (35 m), so a zombie waiting there could otherwise catch them.
 * - Safe limits: faster than 22 km/h for 5 s (a bike or a car) freezes the chase until below 18 km/h for 5 s (FR-21);
 *   when the runner stands still, zombies stop 35 m away; a GPS jump is ignored until 3 fixes agree.
 * - The AI: a route predictor, a tactic picker (direct, intercept, ambush) and the trained Q-table ("learned").
 *   The route predictor learns each stretch as it's run, so later in the same run it already knows the way taken.
 *
 * Distance and Supply Run use the prototype's difficulty profiles and objectives. Endless has no difficulty or timer.
 * Distance: reach the safehouse, 300 m from the start in a random direction. Supply Run: 5 supplies, 1, 2 or 5 km from
 * the start (easy, normal, hard), then the warehouse.
 *
 * @param model what the zombies learned on earlier runs ([end] hands it back), or null for a first run.
 * @param qTable the trained table for the "learned" tactic, or null to leave that tactic out.
 * @param tactics only these tactics, for experiments and tests. Null: the tactic picker chooses from all.
 * @param random random numbers between 0 and 1. Tests pass a seeded one, so a chase can be played again exactly.
 * @param onEnd gets what the zombies learned when the run ends. RunParts saves it on the phone for the next run.
 */
class ZombieChaseEngine(
    model: ChaseModel? = null,
    qTable: QTable? = QTable.bundled(),
    private val tactics: List<Tactic>? = null,
    private val random: () -> Double = { Random.nextDouble() },
    private val onEnd: (ChaseModel) -> Unit = {},
) : ChaseEngine {
    private val predictor = PathPredictor(random, model?.predictor)
    private val bandit = TacticBandit(random, model?.tactics)
    internal val qPolicy: QPolicy? = qTable?.let(::QPolicy)
    private var cfg = ENDLESS
    private var gameMode = GameMode.Endless
    private var distanceM = 0.0
    private var checkpoints = mutableListOf<Checkpoint>()
    private var warehouse: LatLon? = null
    private var suppliesCollected = 0

    /** Distance: where the safehouse is, placed at the run's first position. */
    private var safehouse: LatLon? = null

    /** How many supplies this Supply Run has. 0 in the other game modes. */
    private var supplyCount = 0

    /** True once this run is counted in the route predictor, so [end] counts it only once. */
    private var runRecorded = false

    private data class Checkpoint(val name: String, val point: LatLon, var collected: Boolean = false)

    private var started = false
    private var zombies = mutableListOf<ZombieAgent>()
    private var nextId = 1
    private var spawnCount = 0
    private var lives = Safe.LIVES
    private var over = false

    /** The runner reached the goal. The chase is over then too, but as an escape, not out of lives. */
    private var won = false
    private var activeS = 0.0
    private var graceLeftS = 0.0
    private var vehiclePaused = false
    private var gpsWeak = false
    private var overS = 0.0
    private var underS = 0.0
    private var stillS = 0.0
    private var runner: Runner? = null
    private var lastFix: Fix? = null
    private var track = mutableListOf<LatLon>()
    private var sectorBag = mutableListOf<Int>()
    private var lastSector = -1
    private var jump: Jump? = null
    private var paused = false
    private var caughtThisFix = false

    /** A fix far from the last one, and how many fixes in a row agree with it. */
    private class Jump(val lat: Double, val lon: Double, val n: Int)

    override fun start(at: Fix, difficulty: Difficulty, gameMode: GameMode) {
        this.gameMode = gameMode
        cfg = if (gameMode == GameMode.Endless) ENDLESS else configFor(difficulty)
        started = true
        zombies = mutableListOf()
        nextId = 1
        spawnCount = 0
        lives = Safe.LIVES
        over = false
        won = false
        activeS = 0.0
        distanceM = 0.0
        checkpoints = mutableListOf()
        warehouse = null
        suppliesCollected = 0
        safehouse = null
        supplyCount = if (gameMode == GameMode.SupplyRun) supplyCountFor(difficulty) else 0
        runRecorded = false
        graceLeftS = 0.0
        vehiclePaused = false
        gpsWeak = false
        overS = 0.0
        underS = 0.0
        stillS = 0.0
        runner = null
        lastFix = null
        track = mutableListOf()
        sectorBag = mutableListOf()
        lastSector = -1
        jump = null
        paused = false
    }

    override fun pause() {
        paused = true
    }

    /**
     * The run goes on. The first fix after a pause only puts the runner where they are now, so the zombies don't
     * leap ahead for the time the run was paused. (The prototype has no pause; this is the port's addition.)
     */
    override fun resume() {
        paused = false
        lastFix = null
        jump = null
    }

    override fun onFix(fix: Fix): ChaseState {
        caughtThisFix = false
        if (!started || over || paused) return state()
        val last = lastFix
        val dt = if (last == null) 0.0 else ((fix.timeMs - last.timeMs) / 1000.0).coerceIn(0.0, 10.0)

        // Safe limit: a bad GPS fix freezes everything, so there are no unfair catches.
        gpsWeak = fix.accuracyM > Safe.MAX_GPS_ACCURACY_M
        if (gpsWeak) return state()

        // Safe limit: a sudden jump (a tunnel, Wi-Fi positioning) is ignored until it settles.
        if (last != null && !acceptFix(fix, last)) return state()

        trackRunner(fix)
        lastFix = fix
        val pl = checkNotNull(runner)
        val moved = if (last == null) 0.0 else ChaseGeo.distanceM(last.lat, last.lon, fix.lat, fix.lon)

        // FR-21: faster than running speed (a bike, a car) freezes the whole chase.
        if (pl.speedKmH > Safe.RUN_MAX_KMH) {
            overS += dt
            underS = 0.0
        } else if (pl.speedKmH < Safe.RESUME_BELOW_KMH) {
            underS += dt
            overS = 0.0
        }
        if (!vehiclePaused && overS >= Safe.PAUSE_DEBOUNCE_S) {
            vehiclePaused = true
        } else if (vehiclePaused && underS >= Safe.PAUSE_DEBOUNCE_S) {
            vehiclePaused = false
        }
        if (vehiclePaused) return state()

        // The runner stands still, so the zombies hold at a distance.
        stillS = if (pl.speedKmH < Safe.STOPPED_BELOW_KMH) stillS + dt else 0.0
        val hold = stillS >= Safe.STOPPED_AFTER_S

        activeS += dt // endless has no goal: only the last life ends it
        if (moved < 60.0) distanceM += moved
        if (goalReached(pl)) {
            over = true
            won = true
            return state()
        }
        graceLeftS = max(0.0, graceLeftS - dt)
        val grace = graceLeftS > 0

        // Where the runner is likely to go (the same for every zombie on this fix).
        val heading = pl.heading
        val path = if (heading != null && pl.speedKmH >= 2) {
            val horizon = min(300.0, max(40.0, cfg.lookaheadS * (pl.speedKmH / 3.6)))
            predictor.predictPath(pl.lat, pl.lon, heading, horizon, cfg.minConfidence)
        } else {
            null
        }

        zombies.removeAll { it.distTo(pl.lat, pl.lon) > Safe.FAR_DESPAWN_M }
        if (!grace) spawnIfNeeded()

        val catchR = catchRadiusM()
        val tick = Tick(pl, grace, hold, path, directRangeM = 2 * catchR)
        for (z in zombies) z.update(this, tick, dt)

        // FR-07, NFR-09: a catch is being inside the catch zone on consecutive fixes. Not while the zombies hold back
        // from a runner who stands still: a zombie waiting at the hold distance can be inside the widest catch zone.
        if (hold) {
            for (z in zombies) z.touchCount = 0
        } else if (!grace) {
            for (z in zombies) {
                if (z.mode != ZombieMode.Aggro) {
                    z.touchCount = 0
                    continue
                }
                z.touchCount = if (z.distTo(pl.lat, pl.lon) <= catchR) z.touchCount + 1 else 0
                if (z.touchCount >= Safe.CATCH_CONFIRM_UPDATES) {
                    caught(z)
                    break
                }
            }
        }
        return state()
    }

    /** What the zombies learned on this run, as [end] hands it to [onEnd]. */
    fun model(): ChaseModel = ChaseModel(predictor.toModel(), bandit.toModel())

    /**
     * The run is over: the route predictor counts this run (it learned the track stretch by stretch already), and
     * [onEnd] gets the result.
     */
    override fun end() {
        if (!started) return
        started = false
        if (!runRecorded && track.size >= 3) {
            predictor.finishRun()
            runRecorded = true
        }
        onEnd(model())
    }

    // NFR-09: the catch zone grows with the GPS error.
    private fun catchRadiusM(): Double {
        val acc = runner?.accuracyM ?: 10.0
        return min(Safe.CATCH_MAX_M, max(Safe.CATCH_MIN_M, Safe.CATCH_ACCURACY_FACTOR * acc))
    }

    private fun goalReached(pl: Runner): Boolean = when (gameMode) {
        GameMode.Endless -> false
        GameMode.Distance -> {
            val home = safehouse ?: ChaseGeo.destination(pl.lat, pl.lon, random() * 360.0, checkNotNull(cfg.goalM))
                .also { safehouse = it }
            ChaseGeo.distanceM(pl.lat, pl.lon, home.lat, home.lon) <= pickupRadiusM(pl)
        }
        GameMode.SupplyRun -> {
            if (checkpoints.isEmpty()) createCheckpoints(pl)
            val radius = pickupRadiusM(pl)
            if (warehouse == null) {
                checkpoints.forEach { checkpoint ->
                    if (!checkpoint.collected && ChaseGeo.distanceM(pl.lat, pl.lon, checkpoint.point.lat, checkpoint.point.lon) <= radius) {
                        checkpoint.collected = true
                        suppliesCollected++
                    }
                }
                if (suppliesCollected == checkpoints.size) {
                    val distance = WAREHOUSE_MIN_M + random() * (WAREHOUSE_MAX_M - WAREHOUSE_MIN_M)
                    warehouse = ChaseGeo.destination(pl.lat, pl.lon, random() * 360.0, distance)
                }
                false
            } else {
                val destination = checkNotNull(warehouse)
                ChaseGeo.distanceM(pl.lat, pl.lon, destination.lat, destination.lon) <= radius
            }
        }
    }

    /** A safehouse, a supply or the warehouse counts as reached this close: 2.5 x the GPS accuracy, 25 to 40 m. */
    private fun pickupRadiusM(pl: Runner): Double =
        min(PICKUP_MAX_M, max(PICKUP_MIN_M, Safe.CATCH_ACCURACY_FACTOR * pl.accuracyM))

    /** The supplies, evenly around the start, each at this difficulty's distance from it. */
    private fun createCheckpoints(pl: Runner) {
        val offset = random() * 360.0
        val distance = checkNotNull(cfg.supplyDistanceM)
        checkpoints = MutableList(supplyCount) { index ->
            val bearing = ChaseGeo.norm360(offset + index * (360.0 / supplyCount) + (random() - 0.5) * 40.0)
            Checkpoint("Supply ${index + 1}", ChaseGeo.destination(pl.lat, pl.lon, bearing, distance))
        }
    }

    /** FR-04: the farther away, the faster, but capped. Endless adds +1 km/h per 10 minutes, at most +3. */
    internal fun speedFor(d: Double, cfg: ChaseConfig): Double {
        val far = max(0.0, d - catchRadiusM())
        val ramp = if (gameMode == GameMode.Endless) min(3.0, activeS / 600) else 0.0
        return min(min(cfg.maxKmH + ramp, Safe.ZOMBIE_ABS_MAX_KMH), cfg.baseKmH + ramp + (cfg.boostPer100m * far) / 100)
    }

    internal fun chooseTactic(): Tactic =
        bandit.choose(tactics ?: if (qPolicy != null) Tactic.entries else listOf(Tactic.Direct, Tactic.Intercept, Tactic.Ambush))

    internal fun reportTactic(tactic: Tactic, caught: Boolean) = bandit.report(tactic, caught)

    /**
     * A point on the predicted route that [z] can reach no later than the runner. [first]: the nearest such point
     * (cutting the runner off). Otherwise the farthest (an ambush). Null: it can't cut the runner off.
     */
    internal fun intercept(z: ZombieAgent, zKmH: Double, path: PredictedPath, first: Boolean): PathPoint? {
        val pv = max(checkNotNull(runner).speedKmH / 3.6, 0.8)
        val zv = zKmH / 3.6
        var last: PathPoint? = null
        for (pt in path.points) {
            if (z.distTo(pt.lat, pt.lon) / zv <= pt.alongM / pv) {
                if (first) return pt
                last = pt
            }
        }
        return last
    }

    /** True if the fix is plausible. A jump is ignored until 3 fixes in a row agree, then the runner is moved there. */
    private fun acceptFix(fix: Fix, prev: Fix): Boolean {
        val moved = ChaseGeo.distanceM(prev.lat, prev.lon, fix.lat, fix.lon)
        val secs = (fix.timeMs - prev.timeMs) / 1000.0
        val kmh = if (secs > 0) (moved / secs) * 3.6 else Double.POSITIVE_INFINITY
        if (moved <= Safe.MAX_JUMP_M || kmh <= Safe.MAX_JUMP_KMH) {
            jump = null
            return true
        }
        val j = jump
        val same = j != null && ChaseGeo.distanceM(j.lat, j.lon, fix.lat, fix.lon) <= Safe.MAX_JUMP_M
        val now = Jump(fix.lat, fix.lon, if (same) checkNotNull(j).n + 1 else 1)
        jump = now
        if (now.n >= Safe.JUMP_ACCEPT_FIXES) { // the runner really is somewhere new
            jump = null
            lastFix = fix
            runner = checkNotNull(runner).copy(lat = fix.lat, lon = fix.lon, heading = null)
        }
        return false // this fix isn't used for movement
    }

    private fun trackRunner(fix: Fix) {
        val prev = lastFix
        val moved = if (prev == null) 0.0 else ChaseGeo.distanceM(prev.lat, prev.lon, fix.lat, fix.lon)
        val gpsKmH = fix.speedMps?.toDouble()?.takeIf { it.isFinite() }?.let { it * 3.6 }
        // Without a GPS speed: the distance over the real time between the fixes. [dt] is capped at 10 s, so after a
        // longer gap it would make a jogger look like a bike and freeze the chase.
        val secs = if (prev == null) 0.0 else (fix.timeMs - prev.timeMs) / 1000.0
        val raw = gpsKmH ?: if (secs > 0) (moved / secs) * 3.6 else 0.0
        val old = runner
        val speedKmH = if (old != null) 0.5 * old.speedKmH + 0.5 * raw else raw
        var heading = old?.heading
        if (prev != null && moved >= 4 && raw >= 2) {
            val b = ChaseGeo.bearingDeg(prev.lat, prev.lon, fix.lat, fix.lon)
            heading = if (heading == null) b else ChaseGeo.blendAngle(heading, b, 0.6)
        }
        runner = Runner(fix.lat, fix.lon, speedKmH, heading, fix.accuracyM.toDouble())
        val lastPoint = track.lastOrNull()
        if (lastPoint == null || ChaseGeo.distanceM(lastPoint.lat, lastPoint.lon, fix.lat, fix.lon) >= 10) {
            val point = LatLon(fix.lat, fix.lon)
            val previous = if (track.size >= 2) track[track.size - 2] else null
            track += point
            // Learn this stretch straight away, so the prediction can use it later in the same run.
            if (lastPoint != null) predictor.learnSegment(lastPoint, point, previous)
        }
    }

    /** FR-07: a catch costs a life, starts the grace period, and the zombies back off. No lives left: it's over. */
    private fun caught(z: ZombieAgent) {
        lives--
        graceLeftS = cfg.graceS
        for (o in zombies) o.touchCount = 0
        if (!z.reported) { // this tactic caught the runner
            bandit.report(z.tactic, caught = true)
            z.reported = true
        }
        caughtThisFix = true
        if (lives <= 0) over = true
    }

    /**
     * FR-09, FR-10: more zombies over time, each from a different direction. The opening wave has [ChaseConfig.openingBonus]
     * more than [ChaseConfig.startZombies] and comes closer. After it, the count follows the clock again.
     */
    private fun spawnIfNeeded() {
        val regularAllowed = cfg.startZombies + StrictMath.floor(activeS / cfg.spawnEveryS).toInt()
        val openingCount = cfg.startZombies + cfg.openingBonus
        val allowed = min(cfg.maxZombies, max(regularAllowed, if (spawnCount < openingCount) openingCount else 0))
        while (zombies.size < allowed) {
            val pl = checkNotNull(runner)
            val initialWave = spawnCount < openingCount
            var pos: LatLon? = null
            // Every second zombie is an ambush on the predicted route, once there is history from 2 runs. Not in the
            // opening wave.
            val heading = pl.heading
            if (!initialWave && predictor.runs >= 2 && spawnCount % 2 == 1 && heading != null) {
                val predicted = predictor.predictPath(pl.lat, pl.lon, heading, 150.0, cfg.minConfidence)
                if (predicted.fromHistory) predicted.points.last().let { pos = LatLon(it.lat, it.lon) }
            }
            val at = pos ?: run {
                val sector = nextSector()
                val bearing = ChaseGeo.norm360((heading ?: 0.0) + sector * 45 + (random() - 0.5) * 30)
                val minDist = if (initialWave) Safe.INITIAL_SPAWN_MIN_M else Safe.MIN_SPAWN_DIST_M
                val maxDist = if (initialWave) Safe.INITIAL_SPAWN_MAX_M else Safe.MAX_SPAWN_DIST_M
                val dist = minDist + random() * (maxDist - minDist)
                ChaseGeo.destination(pl.lat, pl.lon, bearing, dist)
            }
            zombies += ZombieAgent(nextId++, at.lat, at.lon, cfg)
            spawnCount++
        }
    }

    /** A shuffled bag of the 8 directions, never the same one twice in a row. */
    private fun nextSector(): Int {
        if (sectorBag.isEmpty()) {
            val bag = MutableList(8) { it }
            for (i in bag.size - 1 downTo 1) {
                val j = StrictMath.floor(random() * (i + 1)).toInt()
                val t = bag[i]
                bag[i] = bag[j]
                bag[j] = t
            }
            if (bag[bag.size - 1] == lastSector) bag.add(0, bag.removeAt(bag.size - 1))
            sectorBag = bag
        }
        lastSector = sectorBag.removeAt(sectorBag.size - 1) // not removeLast(): it crashes on Android before 15
        return lastSector
    }

    private fun state(): ChaseState {
        val outcome = when {
            won -> ChaseOutcome.Escaped
            over -> ChaseOutcome.OutOfLives
            else -> null
        }
        val pl = runner
        val home = safehouse
        val target = when {
            pl == null -> null
            gameMode == GameMode.Distance -> home?.let { ChaseTarget("Safehouse", it.lat, it.lon) }
            gameMode != GameMode.SupplyRun -> null
            warehouse != null -> ChaseTarget("Warehouse", warehouse!!.lat, warehouse!!.lon)
            else -> checkpoints.filterNot { it.collected }
                .minByOrNull { ChaseGeo.distanceM(pl.lat, pl.lon, it.point.lat, it.point.lon) }
                ?.let { ChaseTarget(it.name, it.point.lat, it.point.lon) }
        }
        // As the prototype counts it: the supplies laid out, or before that the number this run will have.
        val suppliesTotal = if (checkpoints.isNotEmpty()) checkpoints.size else supplyCount
        val objective = when (gameMode) {
            GameMode.Endless -> "Endless · ${activeS.toLong() / 60}:${(activeS.toLong() % 60).toString().padStart(2, '0')} · ${distanceM.toInt()} m"
            GameMode.Distance -> {
                val left = if (home != null && pl != null) ChaseGeo.distanceM(pl.lat, pl.lon, home.lat, home.lon) else cfg.goalM ?: 0.0
                "Reach the safehouse: ${left.roundToLong()} m"
            }
            GameMode.SupplyRun -> if (warehouse != null) "All supplies collected: reach the warehouse" else "Collect supplies: $suppliesCollected/$suppliesTotal"
        }
        return ChaseState(
            zombies = zombies.map { Zombie(it.id, it.lat, it.lon) },
            nearestM = if (pl == null) null else zombies.minOfOrNull { it.distTo(pl.lat, pl.lon) },
            caught = caughtThisFix,
            livesLeft = lives,
            frozen = vehiclePaused,
            outcome = outcome,
            distanceM = distanceM,
            goalM = cfg.goalM,
            objective = objective,
            target = target,
            suppliesCollected = suppliesCollected,
            suppliesTotal = suppliesTotal,
            catchZoneM = if (pl == null) null else catchRadiusM(),
        )
    }

    /** For tests and debugging: why each zombie does what it does, by zombie id (FR-08). */
    fun explain(): Map<Int, String> = zombies.associate { it.id to it.why }
}
