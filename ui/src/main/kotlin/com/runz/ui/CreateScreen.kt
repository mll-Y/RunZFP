package com.runz.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.runz.ui.theme.RunZTheme
import com.runz.core.Difficulty
import com.runz.core.GameMode

/**
 * @param map a map for the map box (FR-01), filled in by the app with RunMap from map/. Without one (in the
 *  preview), the box shows a placeholder.
 */
@Composable
fun CreateScreen(
    onDismiss: () -> Unit,
    onStartRun: (GameMode, Difficulty) -> Unit,
    onModeSelected: (GameMode) -> Unit = {},
    modifier: Modifier = Modifier,
    map: (@Composable (Modifier) -> Unit)? = null,
) {
    Dialog(onDismissRequest = onDismiss) {
        CreateScreenContent(
            onDismiss = onDismiss,
            onStartRun = { mode, difficulty ->
                onDismiss()
                onStartRun(mode, difficulty)
            },
            onModeSelected = onModeSelected,
            modifier = modifier,
            map = map,
        )
    }
}

@Composable
fun CreateScreenContent(
    onDismiss: () -> Unit,
    onStartRun: (GameMode, Difficulty) -> Unit,
    onModeSelected: (GameMode) -> Unit = {},
    modifier: Modifier = Modifier,
    map: (@Composable (Modifier) -> Unit)? = null,
) {
    var mode by remember { mutableStateOf(GameMode.Endless) }
    var difficulty by remember { mutableStateOf(Difficulty.Normal) }
    var modeMenu by remember { mutableStateOf(false) }
    var difficultyMenu by remember { mutableStateOf(false) }
    val dialogBackground = Color(0xFFD9D9D9)
    val cardBackground = Color(0xFFE6E6E6)
    val borderColor = Color.Black
    val cancelRed = Color(0xFFD32F2F)
    val startGreen = Color(0xFF388E3C)

    Card(
        modifier = modifier
            .fillMaxWidth(0.78f)
            .border(2.dp, borderColor, RoundedCornerShape(4.dp)),
        shape = RoundedCornerShape(4.dp),
        colors = CardDefaults.cardColors(containerColor = dialogBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // 1. Map Box (Slightly taller map area)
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

            // 2. Gamemode Dropdown Box (Text & triangle moved to the right, tint removed)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .border(1.dp, borderColor, RoundedCornerShape(4.dp)),
                colors = CardDefaults.cardColors(containerColor = cardBackground),
                shape = RoundedCornerShape(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                        text = when (mode) { GameMode.Endless -> "Endless"; GameMode.Distance -> "Distance"; GameMode.SupplyRun -> "Supply Run" },
                            fontSize = 14.sp,
                            color = Color.DarkGray
                        )
                        IconButton(
                            onClick = { modeMenu = true },
                            modifier = Modifier.padding(0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select Gamemode",
                                tint = LocalContentColor.current // Removes forced tint
                            )
                        }
                        DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                            GameMode.entries.forEach { item -> DropdownMenuItem(
                                text = { Text(when (item) { GameMode.Endless -> "Endless"; GameMode.Distance -> "Distance"; GameMode.SupplyRun -> "Supply Run" }) },
                                onClick = { mode = item; modeMenu = false; onModeSelected(item) },
                            ) }
                        }
                    }
                }
            }

            // 3. Difficulty Dropdown Box (Text & triangle moved to the right, tint removed)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .border(1.dp, borderColor, RoundedCornerShape(4.dp)),
                colors = CardDefaults.cardColors(containerColor = cardBackground),
                shape = RoundedCornerShape(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                        text = if (mode == GameMode.Endless) "not used" else difficulty.name.lowercase(),
                            fontSize = 14.sp,
                            color = Color.DarkGray
                        )
                        IconButton(
                            onClick = { difficultyMenu = true },
                            enabled = mode != GameMode.Endless,
                            modifier = Modifier.padding(0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select Difficulty",
                                tint = LocalContentColor.current // Removes forced tint
                            )
                        }
                        DropdownMenu(expanded = difficultyMenu, onDismissRequest = { difficultyMenu = false }) {
                            Difficulty.entries.forEach { item -> DropdownMenuItem(
                                text = { Text(item.name.lowercase()) },
                                onClick = { difficulty = item; difficultyMenu = false },
                            ) }
                        }
                    }
                }
            }

            // 4. Survival Description Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                        text = when (mode) { GameMode.Endless -> "Endless"; GameMode.Distance -> "Distance"; GameMode.SupplyRun -> "Supply Run" },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Text(
                        text = when (mode) {
                            GameMode.Endless -> "Objective: Stay alive as long as possible while more zombies join the chase."
                            GameMode.Distance -> "Objective: Reach the distance goal before the zombies take all your lives."
                            GameMode.SupplyRun -> "Objective: Collect five supplies, then reach the revealed warehouse."
                        },
                    fontSize = 12.sp,
                    color = Color.Black,
                    lineHeight = 16.sp
                )
            }

            // Generous empty space after the text for future mode setting buttons
            Spacer(modifier = Modifier.height(24.dp))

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
                        fontSize = 15.sp,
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
                    onClick = { onStartRun(mode, difficulty) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(cardBackground)
                ) {
                    Text(
                        text = "Start Run",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = startGreen
                    )
                }
            }
        }
    }
}

@Preview(showBackground = false)
@Composable
private fun CreateScreenPreview() {
    RunZTheme {
        CreateScreenContent(
            onDismiss = {},
            onStartRun = { _, _ -> },
            modifier = Modifier.padding(16.dp)
        )
    }
}
