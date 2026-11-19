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

/**
 * @param map a map for the map box (FR-01), filled in by the app with RunMap from map/. Without one (in the
 *  preview), the box shows a placeholder.
 */
@Composable
fun CreateScreen(
    onDismiss: () -> Unit,
    onStartRun: () -> Unit,
    modifier: Modifier = Modifier,
    map: (@Composable (Modifier) -> Unit)? = null,
) {
    Dialog(onDismissRequest = onDismiss) {
        CreateScreenContent(
            onDismiss = onDismiss,
            onStartRun = {
                onDismiss()
                onStartRun()
            },
            modifier = modifier,
            map = map,
        )
    }
}

@Composable
fun CreateScreenContent(
    onDismiss: () -> Unit,
    onStartRun: () -> Unit,
    modifier: Modifier = Modifier,
    map: (@Composable (Modifier) -> Unit)? = null,
) {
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
                            text = "Survival",
                            fontSize = 14.sp,
                            color = Color.DarkGray
                        )
                        IconButton(
                            onClick = { /* TODO: Open dropdown */ },
                            modifier = Modifier.padding(0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select Gamemode",
                                tint = LocalContentColor.current // Removes forced tint
                            )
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
                            text = "medium",
                            fontSize = 14.sp,
                            color = Color.DarkGray
                        )
                        IconButton(
                            onClick = { /* TODO: Open dropdown */ },
                            modifier = Modifier.padding(0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select Difficulty",
                                tint = LocalContentColor.current // Removes forced tint
                            )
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
                    text = "Survival",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Text(
                    text = "Objective: You have to run in an endless challenge where your goal is to stay alive for as long as possible, while more and more zombies steadily join the chase behind you as time goes on.",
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
                    onClick = onStartRun,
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
            onStartRun = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}