# ui

The screens and the theme, built with Jetpack Compose (Android's way of building screens in Kotlin code). All of them are placeholders for now. Owner: Berk.

| File | What it shows |
|---|---|
| [`HomeScreen.kt`](src/main/kotlin/com/runz/ui/HomeScreen.kt) | Start a run in one tap, or open the settings. The Scoreboard box shows the board of the chosen game mode from Divs's server (FR-15), and says which game mode it is |
| [`RunScreen.kt`](src/main/kotlin/com/runz/ui/RunScreen.kt) | The zombies as red dots on the map around the runner (the app fills the map slot), the lives left as hearts, with Pause, Resume and Stop |
| [`SummaryScreen.kt`](src/main/kotlin/com/runz/ui/SummaryScreen.kt) | After a run: the route on the map (the app fills the map slot), time, distance, the pace per kilometre, the score, and whether the runner escaped. The score is the one the leaderboard gets, and the pace is core's (`Pace`), so they match the server. Two buttons the app fills in: "share run data" sends the score to the leaderboard and then says how that went (`ShareStatus`: sharing, shared, couldn't share, or set a name first), and "play again" starts a new run in the same game mode. The scoreboard box shows the board of the run's game mode, the same one as on Home |
| [`SettingsScreen.kt`](src/main/kotlin/com/runz/ui/SettingsScreen.kt) | Settings and privacy. For now the leaderboard name: type a nickname and Save, or Remove it to stay off the leaderboard. Ellia decides what else it must offer |
| [`Scoreboard.kt`](src/main/kotlin/com/runz/ui/Scoreboard.kt) | What the Scoreboard box shows: loading, the board best first with the runner's own line marked, no scores yet, or "couldn't load, check your internet connection" with Try again. The app gives it the board, so ui/ never talks to the server. Placeholder styling. The heading names the game mode, a line says what its scores count, and each score has its unit (`scoreboardTitle`, `scoreMeaning`, `scoreText`) |
| [`Format.kt`](src/main/kotlin/com/runz/ui/Format.kt) | Turns seconds, metres and pace into text, like "2:05", "1.23 km" and "7:09 /km" |
| [`theme/Theme.kt`](src/main/kotlin/com/runz/ui/theme/Theme.kt) | Colours and the theme. Zombie dots are red |

Which screen shows when is decided in [`app/`](../app/), in `RunZApp.kt`.

To see a screen without a phone, open its file in IntelliJ IDEA and switch to the split or design view. Each screen has a `@Preview`.

There are no tests in this module yet.
