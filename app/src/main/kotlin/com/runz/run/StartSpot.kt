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
 * Only for the map's first view: it's never counted as a position, kept or sent. The app asks only once a run has
 * started, with precise location allowed (FR-19, NFR-05). Null when the phone knows no place yet.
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

private fun Location.toFix() = Fix(
    lat = latitude,
    lon = longitude,
    accuracyM = if (hasAccuracy()) accuracy else Float.MAX_VALUE,
    speedMps = null,
    timeMs = time,
)
