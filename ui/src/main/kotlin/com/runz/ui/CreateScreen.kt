package com.runz.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.runz.ui.theme.RunZTheme

private val GamemodeOptions = listOf(
    "Endless Survival",
    "Supply Run",
    "Safe house",
    "Horde escape",
)

private val DifficultyOptions = listOf(
    "easy",
    "medium",
    "hard",
)

private fun gamemodeObjectiveText(gamemode: String): String = when (gamemode) {
    "Supply Run" ->
        "Objective: Collect supplies across checkpoints and make it to extraction while managing zombie pressure along the route."
    "Safe house" ->
        "Objective: Reach and secure the safe house before incoming waves overwhelm your route."
    "Horde escape" ->
        "Objective: Outrun a relentless horde to the escape zone as fast and cleanly as possible."
    else ->
        "Objective: You have to run in an endless challenge where your goal is to stay alive for as long as possible, while more and more zombies steadily join the chase behind you as time goes on."
}

/**
 * @param map a map for the map box (FR-01), filled in by the app with RunMap from map/. Without one (in the
 *  preview), the box shows a placeholder.
 */
@Composable
fun CreateScreen(
    onDismiss: () -> Unit,
    onStartRun: () -> Unit,
    modifier: Modifier = Modifier,
    initialGamemode: String = "Survival",
    map: (@Composable (Modifier) -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CreateScreenContent(
            onDismiss = onDismiss,
            onStartRun = {
                onDismiss()
                onStartRun()
            },
            modifier = modifier,
            initialGamemode = initialGamemode,
            map = map,
        )
    }
}

@Composable
fun CreateScreenContent(
    onDismiss: () -> Unit,
    onStartRun: () -> Unit,
    modifier: Modifier = Modifier,
    initialGamemode: String = "Survival",
    map: (@Composable (Modifier) -> Unit)? = null,
) {
    val dialogBackground = Color(0xFFD9D9D9)
    val cardBackground = Color(0xFFE6E6E6)
    val borderColor = Color.Black
    val cancelRed = Color(0xFFD32F2F)
    val startGreen = Color(0xFF388E3C)

    var selectedGamemode by remember(initialGamemode) { mutableStateOf(initialGamemode) }
    var gamemodeExpanded by remember { mutableStateOf(false) }

    var selectedDifficulty by remember { mutableStateOf("medium") }
    var difficultyExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth(0.78f)
            .widthIn(min = 240.dp, max = 380.dp)
            .heightIn(min = 560.dp)
            .border(2.dp, borderColor, RoundedCornerShape(4.dp)),
        shape = RoundedCornerShape(4.dp),
        colors = CardDefaults.cardColors(containerColor = dialogBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // 1. Map Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .border(1.dp, borderColor, RoundedCornerShape(4.dp))
                    .background(Color(0xFFC4C4C4)),
                contentAlignment = Alignment.Center
            ) {
                if (map != null) {
                    map(Modifier.fillMaxSize())
                } else {
                    Text(
                        text = "Map Placeholder",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.DarkGray
                    )
                }
            }

            // Space between Map and Gamemode
            Spacer(modifier = Modifier.height(12.dp))

            // 2. Gamemode Dropdown Box
            Box(modifier = Modifier.fillMaxWidth()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .border(1.dp, borderColor, RoundedCornerShape(4.dp))
                        .clickable { gamemodeExpanded = true },
                    colors = CardDefaults.cardColors(containerColor = cardBackground),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Gamemode",
                            fontSize = 14.sp,
                            color = Color.Black
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedGamemode,
                                fontSize = 14.sp,
                                color = Color.DarkGray
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select Gamemode",
                                tint = LocalContentColor.current,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = gamemodeExpanded,
                    onDismissRequest = { gamemodeExpanded = false },
                    modifier = Modifier.background(cardBackground)
                ) {
                    GamemodeOptions.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option,
                                    fontSize = 14.sp,
                                    color = Color.Black
                                )
                            },
                            onClick = {
                                selectedGamemode = option
                                gamemodeExpanded = false
                            }
                        )
                    }
                }
            }

            // Space between Gamemode and Difficulty
            Spacer(modifier = Modifier.height(8.dp))

            // 3. Difficulty Dropdown Box
            Box(modifier = Modifier.fillMaxWidth()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .border(1.dp, borderColor, RoundedCornerShape(4.dp))
                        .clickable { difficultyExpanded = true },
                    colors = CardDefaults.cardColors(containerColor = cardBackground),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Difficulty",
                            fontSize = 14.sp,
                            color = Color.Black
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedDifficulty,
                                fontSize = 14.sp,
                                color = Color.DarkGray
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select Difficulty",
                                tint = LocalContentColor.current,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = difficultyExpanded,
                    onDismissRequest = { difficultyExpanded = false },
                    modifier = Modifier.background(cardBackground)
                ) {
                    DifficultyOptions.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option,
                                    fontSize = 14.sp,
                                    color = Color.Black
                                )
                            },
                            onClick = {
                                selectedDifficulty = option
                                difficultyExpanded = false
                            }
                        )
                    }
                }
            }

            // Space between Difficulty and Description
            Spacer(modifier = Modifier.height(16.dp))

            // 4. Gamemode Description Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp)
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = selectedGamemode,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Text(
                    text = gamemodeObjectiveText(selectedGamemode),
                    fontSize = 14.sp,
                    color = Color.Black,
                    lineHeight = 16.sp
                )
            }

            // Space between Description and Action Buttons
            Spacer(modifier = Modifier.height(80.dp))

            // 5. Cancel Run & Start Run Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .border(1.dp, borderColor, RoundedCornerShape(4.dp)),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(cardBackground)
                ) {
                    Text(
                        text = "Cancel Run",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = cancelRed
                    )
                }

                Box(
                    modifier = Modifier
                        .background(borderColor)
                        .width(1.dp)
                        .height(46.dp)
                )

                TextButton(
                    onClick = onStartRun,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(cardBackground)
                ) {
                    Text(
                        text = "Start Run",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = startGreen
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CreateScreenPreview() {
    RunZTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            CreateScreenContent(
                onDismiss = {},
                onStartRun = {}
            )
        }
    }
}