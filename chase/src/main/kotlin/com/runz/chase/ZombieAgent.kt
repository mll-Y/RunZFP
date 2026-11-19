package com.runz.chase

import kotlin.math.max
import kotlin.math.min

/** What a zombie is doing (Denzel's state machine): Idle -> Aggro -> Search -> Idle, and Retreat after a catch. */
internal enum class ZombieMode { Idle, Aggro, Search, Retreat }

/** Where the runner is, as the chase sees it: [speedKmH] smoothed, [heading] null until they've moved. */
internal data class Runner(val lat: Double, val lon: Double, val speedKmH: Double, val heading: Double?, val accuracyM: Double)

/** What every zombie needs to know for one fix. */
internal class Tick(
    val runner: Runner,
    val grace: Boolean,
    val hold: Boolean,
    val path: PredictedPath?,
    val directRangeM: Double,
)

/**
 * One zombie, ported from the prototype's Zombie class. [why] says in one line why it does what it does (FR-08).
 */
internal class ZombieAgent(val id: Int, var lat: Double, var lon: Double, private val cfg: ChaseConfig) {
    var mode = ZombieMode.Idle
        private set
    var speedKmH = 0.0
        private set
    var touchCount = 0
    var tactic = Tactic.Intercept
        private set

    /** True when the result of this chase was already given to the tactic picker. */
    var reported = true
    var why = "just spawned"
        private set

    private var searchLeftS = 0.0
    private var lastTarget: LatLon? = null

    fun distTo(lat2: Double, lon2: Double) = ChaseGeo.distanceM(lat, lon, lat2, lon2)

    private fun set(mode: ZombieMode, why: String) {
        this.mode = mode
        touchCount = 0
        this.why = why
    }

    /** A new chase starts: the tactic picker chooses how. */
    private fun engage(engine: ZombieChaseEngine, why: String) {
        tactic = engine.chooseTactic()
        reported = false
        set(ZombieMode.Aggro, "$why; tactic $tactic")
    }

    /** Moves toward a target. Never past it, and never closer than 35 m to a runner who stands still. */
    private fun approach(target: LatLon, kmh: Double, dt: Double, hold: Boolean, distToRunner: Double) {
        var m = min((kmh / 3.6) * dt, ChaseGeo.distanceM(lat, lon, target.lat, target.lon))
        if (hold) m = min(m, max(0.0, distToRunner - Safe.HOLD_DIST_M))
        if (m <= 0) return
        val p = ChaseGeo.destination(lat, lon, ChaseGeo.bearingDeg(lat, lon, target.lat, target.lon), m)
        lat = p.lat
        lon = p.lon
    }

    fun update(engine: ZombieChaseEngine, tick: Tick, dt: Double) {
        val p = tick.runner
        val d = distTo(p.lat, p.lon)
        if (tick.grace && mode != ZombieMode.Retreat) set(ZombieMode.Retreat, "runner was caught: backing off")
        when (mode) {
            ZombieMode.Idle -> {
                if (d <= cfg.aggroM) {
                    engage(engine, "runner inside aggro radius (${ChaseGeo.fmt(d, 0)} m <= ${ChaseGeo.fmt(cfg.aggroM, 0)} m)")
                } else {
                    speedKmH = Safe.IDLE_KMH
                    approach(LatLon(p.lat, p.lon), Safe.IDLE_KMH, dt, tick.hold, d)
                    why = "IDLE: shambling toward runner"
                }
            }

            ZombieMode.Aggro -> {
                if (d > cfg.aggroM + cfg.loseMarginM) {
                    searchLeftS = cfg.searchS
                    if (!reported) { // the runner got away
                        engine.reportTactic(tactic, caught = false)
                        reported = true
                    }
                    set(ZombieMode.Search, "runner outpaced us (${ChaseGeo.fmt(d, 0)} m away)")
                } else {
                    chase(engine, tick, d, dt)
                }
            }

            ZombieMode.Search -> {
                searchLeftS -= dt
                if (d <= cfg.aggroM) {
                    engage(engine, "found the runner again during search")
                } else if (searchLeftS <= 0) {
                    set(ZombieMode.Idle, "lost the runner completely")
                } else {
                    speedKmH = cfg.baseKmH
                    lastTarget?.let { approach(it, cfg.baseKmH, dt, tick.hold, d) }
                    why = "SEARCH: heading to last known target, ${ChaseGeo.fmt(searchLeftS, 0)} s left"
                }
            }

            ZombieMode.Retreat -> {
                if (!tick.grace) {
                    set(ZombieMode.Idle, "grace period over")
                } else {
                    speedKmH = cfg.baseKmH
                    if (d < Safe.RETREAT_DIST_M) {
                        val away = ChaseGeo.destination(lat, lon, ChaseGeo.bearingDeg(p.lat, p.lon, lat, lon), 50.0)
                        approach(away, cfg.baseKmH, dt, hold = false, distToRunner = d)
                    }
                    why = "RETREAT: giving the runner room after a catch"
                }
            }
        }
    }

    private fun chase(engine: ZombieChaseEngine, tick: Tick, d: Double, dt: Double) {
        val speed = engine.speedFor(d, cfg)
        var target = LatLon(tick.runner.lat, tick.runner.lon)
        var how = "straight at runner"
        val qPolicy = engine.qPolicy
        val path = tick.path
        if (tactic == Tactic.Learned && qPolicy != null) {
            target = qPolicy.aim(this, tick.runner, d)
            how = "following the learned Q-policy"
        } else if (tactic != Tactic.Direct && d > tick.directRangeM && path != null) {
            val ambush = tactic == Tactic.Ambush
            engine.intercept(this, speed, path, first = !ambush)?.let { hit ->
                target = LatLon(hit.lat, hit.lon)
                val source = if (path.fromHistory) "history" else "random"
                how = "${if (ambush) "ambushing far ahead on" else "cutting off via"} $source prediction"
            }
        }
        lastTarget = target
        speedKmH = speed
        approach(target, speed, dt, tick.hold, d)
        why = "AGGRO [$tactic]: $how; ${ChaseGeo.fmt(speed, 1)} km/h because runner is ${ChaseGeo.fmt(d, 0)} m away"
    }
}
