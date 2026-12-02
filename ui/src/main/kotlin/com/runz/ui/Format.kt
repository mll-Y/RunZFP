package com.runz.ui

import java.util.Locale

/** 125 seconds -> "2:05". */
internal fun formatDuration(seconds: Long): String = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)

/** 1234.5 metres -> "1.23 km". */
internal fun formatDistance(metres: Double): String = String.format(Locale.ROOT, "%.2f km", metres / 1000)

/** A pace of 429 seconds per kilometre -> "7:09 /km". No pace (no distance, no time, or hardly moved) -> "-:-- /km". */
internal fun formatPace(secondsPerKm: Long?): String =
    if (secondsPerKm == null) "-:-- /km" else String.format(Locale.ROOT, "%d:%02d /km", secondsPerKm / 60, secondsPerKm % 60)
