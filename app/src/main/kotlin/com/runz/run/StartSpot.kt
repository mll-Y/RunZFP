package com.runz.run

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import com.runz.core.Fix

/**
 * Where the phone last knew it was, for the run screen's map to start on (27 Nov 2026). Without it the map opens on
 * the whole country and only jumps to the runner at the first GPS position, which can take a while.
 *
 * Only for the map's first view, and only when the runner has allowed the map. It's never counted as a position or
 * kept, and the place itself isn't sent. But the map then asks OpenFreeMap for the tiles around it, so OpenFreeMap
 * sees that area, as it does for the map during the run. The app asks only once a run has started, with precise
 * location allowed (FR-19, NFR-05). Null when the phone knows no place yet.
 */
fun lastKnownSpot(context: Context): Fix? {
    if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
        return null
    }
    val manager = context.getSystemService(LocationManager::class.java) ?: return null
    val providers = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
    }.filter { it in manager.allProviders }
    val newest = providers
        .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
        .maxByOrNull { it.elapsedRealtimeNanos }
        ?: return null
    return newest.toFix()
}

/**
 * [read] (the last known place) only when the runner has allowed the map, or else null without reading it: with no
 * map there's nothing to start on, so the place isn't needed (Ilias, #35: only collect what you need).
 */
fun startSpotIfMapAllowed(mapAllowed: Boolean, read: () -> Fix?): Fix? = if (mapAllowed) read() else null

private fun Location.toFix() = Fix(
    lat = latitude,
    lon = longitude,
    accuracyM = if (hasAccuracy()) accuracy else Float.MAX_VALUE,
    speedMps = null,
    timeMs = time,
)
