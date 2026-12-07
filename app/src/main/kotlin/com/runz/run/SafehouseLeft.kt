package com.runz.run

import com.runz.chase.safehouseDistanceFor
import com.runz.core.ChaseTarget
import com.runz.core.Difficulty
import com.runz.core.Geo
import com.runz.core.Fix

/**
 * Distance's HUD (Berk's "Distance to safe house"): how far the runner still is from the safehouse. Since 7 Dec 2026
 * the safehouse is a place 300 m from the start (Denzel), not a distance to run, so this is the straight line to it.
 * Before the chase has placed it (no first position yet): how far away it will be.
 *
 * @param target the chase's target. In Distance it's the safehouse.
 */
fun safehouseLeftM(target: ChaseTarget?, runner: Fix?, difficulty: Difficulty): Double =
    if (target != null && runner != null) {
        Geo.distanceM(runner.lat, runner.lon, target.lat, target.lon)
    } else {
        safehouseDistanceFor(difficulty)
    }
