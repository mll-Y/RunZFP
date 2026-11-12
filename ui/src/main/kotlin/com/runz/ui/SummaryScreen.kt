package com.runz.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.runz.core.RunSummary
import com.runz.ui.theme.RunZTheme

/**
 * Placeholder Summary screen after a run (FR-11): time, distance, and whether the runner escaped.
 * TODO(Berk): the real run summary screen.
 */
@Composable
fun SummaryScreen(
    summary: RunSummary,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Run summary", style = MaterialTheme.typography.headlineMedium)
        Text("Time: ${formatDuration(summary.durationS)}", style = MaterialTheme.typography.titleLarge)
        Text("Distance: ${formatDistance(summary.distanceM)}", style = MaterialTheme.typography.titleLarge)
        Text(if (summary.escaped) "You escaped!" else "You were caught", style = MaterialTheme.typography.titleLarge)
        Text("Zombies escaped: ${summary.zombiesEscaped}")
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(64.dp)) { Text("Back to home") }
    }
}

@Preview(showBackground = true)
@Composable
private fun SummaryScreenPreview() {
    RunZTheme {
        SummaryScreen(RunSummary(startedAtMs = 0, durationS = 299, distanceM = 897.0, escaped = true, zombiesEscaped = 3), onDone = {})
    }
}
