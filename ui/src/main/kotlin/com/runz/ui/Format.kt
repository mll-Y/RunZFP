package com.runz.ui

import java.util.Locale

/** 125 seconds -> "2:05". */
internal fun formatDuration(seconds: Long): String = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)

/** 1234.5 metres -> "1.23 km". */
internal fun formatDistance(metres: Double): String = String.format(Locale.ROOT, "%.2f km", metres / 1000)
