package com.runz.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.runz.ui.theme.RunZTheme

/**
 * Placeholder Settings and Privacy screen.
 * TODO(Berk): the screen. TODO(Ellia): what it must offer, for example consent that is as easy to withdraw
 *  as to give, and deleting stored runs (NFR-06).
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings and privacy", style = MaterialTheme.typography.headlineMedium)
        Text("Placeholder. Difficulty (FR-20), consent and data deletion (NFR-06) will be set here.")
        OutlinedButton(onClick = onBack) { Text("Back") }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    RunZTheme { SettingsScreen(onBack = {}) }
}
