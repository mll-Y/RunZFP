package com.runz.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.runz.core.DisplayName
import com.runz.ui.theme.RunZTheme

/**
 * Settings and privacy. For now it has the leaderboard name (FR-15) only.
 * TODO(Berk): the screen's design. TODO(Ellia): what else it must offer, for example consent that is as easy to
 *  withdraw as to give, and deleting stored runs (NFR-06).
 *
 * @param displayName the saved leaderboard name, or null when the runner hasn't set one.
 * @param onSaveDisplayName saves what the runner typed. The app cleans it up ([DisplayName.clean]); saving an
 *  empty name takes the runner off the leaderboard.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    displayName: String? = null,
    onSaveDisplayName: (String) -> Unit = {},
) {
    // What's in the box. It starts as the saved name, and again whenever the saved name changes.
    var typed by rememberSaveable(displayName) { mutableStateOf(displayName.orEmpty()) }
    val changed = DisplayName.clean(typed) != displayName

    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings and privacy", style = MaterialTheme.typography.headlineMedium)

        Text("Leaderboard name", style = MaterialTheme.typography.titleMedium)
        Text(
            "With a name, your score goes on the leaderboard after each run, under that name. " +
                "Without one, nothing is sent. Use a nickname, not your real name.",
        )
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it.take(DisplayName.MAX_LENGTH) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Nickname") },
            singleLine = true,
            supportingText = { Text("${typed.length}/${DisplayName.MAX_LENGTH}") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (changed) onSaveDisplayName(typed) }),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onSaveDisplayName(typed) }, enabled = changed) { Text("Save") }
            OutlinedButton(onClick = { onSaveDisplayName("") }, enabled = displayName != null) { Text("Remove") }
        }
        Text(
            if (displayName == null) {
                "You're not on the leaderboard."
            } else {
                "On the leaderboard as \"$displayName\". Removing the name stops sending scores; " +
                    "scores already sent stay on the board for now."
            },
            style = MaterialTheme.typography.bodySmall,
        )

        Text("Placeholder. Difficulty (FR-20), consent and data deletion (NFR-06) will be set here.")
        OutlinedButton(onClick = onBack) { Text("Back") }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    RunZTheme { SettingsScreen(onBack = {}, displayName = "swift otter") }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenNoNamePreview() {
    RunZTheme { SettingsScreen(onBack = {}) }
}
