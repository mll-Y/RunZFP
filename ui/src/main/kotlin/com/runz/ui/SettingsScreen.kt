package com.runz.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.runz.core.DisplayName
import com.runz.privacy.Consent
import com.runz.ui.theme.RunZTheme
import java.time.LocalDate

/** Scrollable first-launch consent and later privacy settings. Choices are saved as they change. */
@Composable
fun SettingsScreen(
    consent: Consent,
    onConsentChange: (Consent) -> Unit,
    onBack: () -> Unit,
    onboarding: Boolean = false,
    onContinue: () -> Unit = {},
    modifier: Modifier = Modifier,
    displayName: String? = null,
    onSaveDisplayName: (String) -> Unit = {},
    soundCues: Boolean = true,
    onSoundCuesChange: (Boolean) -> Unit = {},
    vibrationCues: Boolean = true,
    onVibrationCuesChange: (Boolean) -> Unit = {},
) {
    var birthDate by remember { mutableStateOf("") }
    var ageMessage by remember { mutableStateOf("") }
    var typed by remember(displayName) { mutableStateOf(displayName.orEmpty()) }
    val nameChanged = DisplayName.clean(typed) != displayName

    MaterialTheme(colorScheme = blackAndWhiteScheme) {
        Surface(modifier = modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    if (onboarding) "Before your first run" else "Consent and privacy",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
                Text(
                    "RunZ is for people aged 16 and older. Your date of birth is checked on this phone and discarded; only your age confirmation is saved.",
                    color = Color.White,
                )

                if (consent.oldEnough) {
                    Text("Age confirmed (16+)", color = Color.White)
                    OutlinedButton(
                        onClick = {
                            onConsentChange(consent.copy(oldEnough = false))
                            ageMessage = "Age confirmation removed. Confirm again before starting a run."
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    ) { Text("Remove age confirmation", color = Color.White) }
                } else {
                    OutlinedTextField(
                        value = birthDate,
                        onValueChange = { birthDate = it },
                        label = { Text("Date of birth (YYYY-MM-DD)", color = Color.White) },
                        supportingText = { Text("Used only to check that you are at least 16.", color = Color.White) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color.White,
                            unfocusedLabelColor = Color.White,
                            focusedSupportingTextColor = Color.White,
                            unfocusedSupportingTextColor = Color.White,
                            cursorColor = Color.White,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.White,
                            focusedContainerColor = Color.Black,
                            unfocusedContainerColor = Color.Black,
                        ),
                    )
                    Button(
                        onClick = {
                            val date = runCatching { LocalDate.parse(birthDate.trim()) }.getOrNull()
                            val eligible = date != null && !date.isAfter(LocalDate.now().minusYears(16))
                            onConsentChange(consent.copy(oldEnough = eligible))
                            ageMessage = if (eligible) "Age confirmed. Your date of birth was discarded."
                            else "Enter a valid date showing you are at least 16."
                            birthDate = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
                    ) { Text("Check age", color = Color.White) }
                }
                if (ageMessage.isNotBlank()) {
                    Text(ageMessage, style = MaterialTheme.typography.bodySmall, color = Color.White)
                }

                Text("Your choices", style = MaterialTheme.typography.titleMedium, color = Color.White)
                ConsentChoice(
                    checked = consent.agreed,
                    onCheckedChange = { onConsentChange(consent.copy(agreed = it)) },
                    title = "Use my location during a run",
                    detail = "RunZ needs precise location while a run is active. Positions and the route stay in memory and are discarded when the run is reset. Withdrawing this choice ends an active run.",
                )
                ConsentChoice(
                    checked = consent.saveRunHistory,
                    onCheckedChange = { onConsentChange(consent.copy(saveRunHistory = it)) },
                    title = "Keep my run history (optional)",
                    detail = "RunZ keeps summaries in memory on this phone until the app closes. It sends the run ID, start time, duration, distance, pace and app version to the RunZ server; no route or GPS positions are sent. Turning this off stops future saves and deletes summaries the app can identify. The server knows this installation by a random ID kept on this phone. Reinstalling makes a new ID, so deletion across reinstalls is not available yet.",
                )
                ConsentChoice(
                    checked = consent.useOpenFreeMap,
                    onCheckedChange = { onConsentChange(consent.copy(useOpenFreeMap = it)) },
                    title = "Load map tiles from OpenFreeMap (optional)",
                    detail = "OpenFreeMap can see your device's IP address and the area shown on the map. Map tiles are not loaded unless you choose this.",
                )

                // FR-18 (Rafiq, 7 Dec 2026): both on until the runner turns them off. A placeholder: the switches work,
                // but there's no design yet. TODO(Berk): where and how they show.
                Text("During a run", style = MaterialTheme.typography.titleMedium, color = Color.White)
                ConsentChoice(
                    checked = soundCues,
                    onCheckedChange = onSoundCuesChange,
                    title = "Sound cues",
                    detail = "Beeps that get faster as the nearest zombie gets closer, and a tone when you're caught, pick up a supply or the chase ends. They play over your music, so you rarely need to look at the screen.",
                )
                ConsentChoice(
                    checked = vibrationCues,
                    onCheckedChange = onVibrationCuesChange,
                    title = "Vibration",
                    detail = "The phone buzzes with the same cues.",
                )

                Text("Leaderboard (optional)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    "Choose a nickname to send your scores to the leaderboard. Without a nickname, no score is sent. Use a nickname, not your real name. Scores contain no route or GPS positions. A score is sent with a random ID for this installation, so the board can keep your scores apart from other players'.",
                    color = Color.White,
                )
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it.take(DisplayName.MAX_LENGTH) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Leaderboard nickname", color = Color.White) },
                    singleLine = true,
                    supportingText = { Text("${typed.length}/${DisplayName.MAX_LENGTH}", color = Color.White) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (nameChanged) onSaveDisplayName(typed) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = Color.White,
                        focusedSupportingTextColor = Color.White,
                        unfocusedSupportingTextColor = Color.White,
                        cursorColor = Color.White,
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.White,
                        focusedContainerColor = Color.Black,
                        unfocusedContainerColor = Color.Black,
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { onSaveDisplayName(typed) },
                        enabled = nameChanged,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Black,
                            contentColor = Color.White,
                            disabledContainerColor = Color.Black,
                            disabledContentColor = Color.White,
                        ),
                    ) { Text("Save nickname", color = Color.White) }
                    OutlinedButton(
                        onClick = { typed = ""; onSaveDisplayName("") },
                        enabled = displayName != null,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    ) { Text("Remove", color = Color.White) }
                }
                Text(
                    if (displayName == null) "You're not on the leaderboard."
                    else "On the leaderboard as \"$displayName\". Removing the name stops sending scores; scores already sent remain on the board for now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                )

                Text(
                    "Run summaries never include GPS positions. The app does not back up its data to cloud storage or transfer it to a new phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                )
                if (onboarding) {
                    Button(
                        onClick = onContinue,
                        enabled = consent.oldEnough && consent.agreed,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Black,
                            contentColor = Color.White,
                            disabledContainerColor = Color.Black,
                            disabledContentColor = Color.White,
                        ),
                    ) { Text("Agree and continue", color = Color.White) }
                    Text(
                        "Age confirmation and location consent are needed to start a run.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                    )
                } else {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    ) { Text("Back", color = Color.White) }
                }
            }
        }
    }
}

@Composable
private fun ConsentChoice(checked: Boolean, onCheckedChange: (Boolean) -> Unit, title: String, detail: String) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = Color.White,
                uncheckedColor = Color.White,
                checkmarkColor = Color.Black,
            ),
        )
        Column(Modifier.padding(top = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Color.White)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    RunZTheme { SettingsScreen(Consent(), onConsentChange = {}, onBack = {}, onboarding = true) }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenWithNicknamePreview() {
    RunZTheme {
        SettingsScreen(
            Consent(),
            onConsentChange = {},
            onBack = {},
            displayName = "swift otter",
        )
    }
}

private val blackAndWhiteScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    outline = Color.White,
)
