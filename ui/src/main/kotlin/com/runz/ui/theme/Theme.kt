package com.runz.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Zombie dots are red (FR-01). */
val ZombieRed = Color(0xFFE53935)

/**
 * Placeholder theme: Material 3 defaults.
 * TODO(Berk): the visual system from Figma, with strong contrast so the screen reads at a glance (NFR-03).
 */
@Composable
fun RunZTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}
