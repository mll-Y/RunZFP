# Consent text

The words the runner reads before agreeing, and again in Settings when they want to withdraw. Ilias writes them. Berk puts them on the screens in `ui/`.

What the text must do (Ilias's consent rules, 17 Nov 2026):

- Tick boxes start empty.
- Withdrawing is as easy as giving consent.
- Ask for explicit consent to keep the run history.
- Name the map provider. Today that's OpenFreeMap (`docs/decisions.md`, "The map").
- Say the app is for people aged 16 and older. Whether it stays 16+ is still a group question (NFR-08).

## The text

**RunZ is for people aged 16 and older.** Enter your date of birth to check your age. RunZ checks it on this phone and discards it; only the age confirmation is saved.

RunZ needs your precise location while a run is active. Your positions and route stay in memory, are used to run the game, and are discarded when the run is reset. If you withdraw this choice during a run, tracking stops and the run ends.

You can separately choose whether RunZ keeps your run history. If you agree, RunZ keeps summaries in memory on this phone until the app closes. It sends the run ID, start time, duration, distance, pace and app version to the RunZ server. No route or GPS positions are sent. Turn this choice off in Settings to stop saving and delete summaries RunZ can identify. The server knows this installation by a random ID kept on this phone, made the first time RunZ sends a summary or a score. Reinstalling makes a new ID, so RunZ cannot yet remove records across app reinstalls; this needs to be fixed before release.

You can separately allow map tiles from **OpenFreeMap**. Its servers can see your device's IP address and the area shown on the map. Map requests are made only when you choose this.

The leaderboard is optional. Setting a nickname is how you opt in. After a run, RunZ sends the nickname, score and game mode only when you tap "share run data", never your route or GPS positions. The score is sent with the random ID for this installation, so the board can keep your scores apart from other players'. Remove the nickname in Settings to stop sending future scores; scores already sent remain on the board for now.

This page appears when you first open RunZ and can be reviewed again in Settings. All choices are off on first launch. You can change them at any time in Settings. RunZ does not back up its data to cloud storage or copy it to a new phone. RunZ is a student prototype; the minimum age remains subject to the group's NFR-08 decision.
