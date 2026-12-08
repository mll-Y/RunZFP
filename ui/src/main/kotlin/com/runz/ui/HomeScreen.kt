package com.runz.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.runz.ui.theme.RunZTheme
import com.runz.core.GameMode

/**
 * @param createMap the map in the Create Game box (FR-01), filled in by the app with RunMap from map/.
 * @param scoreboard the board from Divs's server for the Scoreboard box (FR-15), from the app. Without one (in the
 *  preview), the box shows its placeholder.
 * @param onRetryScoreboard loads the board again after it couldn't be loaded.
 * @param scoreboardMode the game mode [scoreboard] is for. The box says so, and what its scores count.
 * @param gameMode the game mode chosen last (a card or the Create Game dropdown). CREATE GAME opens on it.
 */
@Composable
fun HomeScreen(
    onStart: (GameMode, com.runz.core.Difficulty) -> Unit,
    onGameModeSelected: (GameMode) -> Unit = {},
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    createMap: (@Composable (Modifier) -> Unit)? = null,
    scoreboard: Scoreboard? = null,
    onRetryScoreboard: () -> Unit = {},
    scoreboardMode: GameMode? = null,
    gameMode: GameMode = GameMode.Endless,
) {
    val cardDark = Color(0xFF1E2229)
    val customBackground = Color(0xFF151515)
    val customRed = Color(0xFF800202)
    var showCreateDialog by remember { mutableStateOf(false) }
    // The game mode the app has chosen (the scoreboard shows the same one), so CREATE GAME opens on it, also after a
    // run or a cancelled dialog.
    var selectedGamemode by remember(gameMode) { mutableStateOf(gamemodeName(gameMode)) }

    // Root column with space-between layout
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(customBackground),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top section group (Header image + Game Modes + Scoreboard Placeholder)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Part 1: Top Header Section
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.cover_runz),
                    contentDescription = "Main Screen Header",
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.Crop
                )
            }

            // Part 2: Middle Section - Game Modes Header + White Line + Horizontal Scroll
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "Game modes",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )

                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth(),
                    thickness = 1.dp,
                    color = Color.White
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(3) { index ->
                        val (modeTitle, modeDrawable) = when (index) {
                            0 -> "Endless Survival" to R.drawable.survival_coverart
                            1 -> "Supply Run" to R.drawable.supplyrun_coverart
                            else -> "Safe house" to R.drawable.safehouse_coverart
                        }

                        Card(
                            modifier = Modifier
                                .height(110.dp)
                                .width(170.dp)
                                .clickable {
                                    selectedGamemode = modeTitle
                                    // The scoreboard below follows the chosen game mode.
                                    gameModeFor(modeTitle)?.let(onGameModeSelected)
                                    showCreateDialog = true
                                },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = cardDark)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Image(
                                    painter = painterResource(id = modeDrawable),
                                    contentDescription = modeTitle,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Text(
                                    text = modeTitle,
                                    modifier = Modifier.padding(8.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Part 3: Scoreboard Area Placeholder (Text, White Line, and Box area)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = scoreboardTitle(scoreboardMode),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )

                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth(),
                    thickness = 1.dp,
                    color = Color.White
                )

                scoreboardMode?.let { ScoreMeaning(it) }

                // The board from Divs's server (FR-15), or the placeholder in the preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp, max = 260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (scoreboard != null) {
                        ScoreboardContent(
                            scoreboard = scoreboard,
                            onRetry = onRetryScoreboard,
                            modifier = Modifier.padding(top = 8.dp),
                            mode = scoreboardMode,
                        )
                    } else {
                        Text(
                            text = "Scoreboard content goes here",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.Gray
                        )
                    }
                }
            }
        }

        // Part 4: Bottom Action Area (Create Game Button & Red Bottom Navigation Bar)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = customRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                ) {
                    Text(
                        "CREATE GAME",
                        fontSize = 33.dp.value.sp,
                        color = Color.White
                    )
                }
            }

            // Taller, Larger Red Bottom Navigation Bar (Friends List -> Home -> Settings)
            HorizontalDivider(modifier = Modifier.fillMaxWidth(), thickness = 0.5.dp, color = Color.DarkGray)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(customRed)
                    .padding(vertical = 22.dp, horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Friends List Nav Destination
                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .clickable { /* Handle Friends List navigation */ },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.People,
                        contentDescription = "Friends List",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(40.dp)
                    )
                }

                // 2. Home Nav Destination
                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .clickable { /* Handle Home navigation */ },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = "Home",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }

                // 3. Settings Nav Destination
                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .clickable { onOpenSettings() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }

        // Create Game Popup Dialog
        if (showCreateDialog) {
            CreateScreen(
                onDismiss = { showCreateDialog = false },
                onStartRun = { mode, difficulty ->
                    showCreateDialog = false
                    onStart(mode, difficulty)
                },
                onModeSelected = onGameModeSelected,
                initialGamemode = selectedGamemode,
                map = createMap,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    RunZTheme {
        HomeScreen(onStart = { _, _ -> }, onOpenSettings = {})
    }
}