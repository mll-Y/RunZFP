package com.runz.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.runz.ui.theme.RunZTheme

/**
 * Placeholder Home screen: start a run in one tap (NFR-11), or open the settings.
 * TODO(Berk): the real Home screen from the Figma flows.
 */
@Composable
fun HomeScreen(
    onStart: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("RunZ", style = MaterialTheme.typography.displayMedium)
        Text("Placeholder screen. Runs use a sample route (fake GPS) for now.")
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(72.dp)) {
            Text("Start run", style = MaterialTheme.typography.titleLarge)
        }
        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Settings and privacy")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    RunZTheme { HomeScreen(onStart = {}, onOpenSettings = {}) }
}
