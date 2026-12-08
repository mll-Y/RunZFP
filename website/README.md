# RunZ website

The public landing page for RunZ: what the game is, how to play, the game modes, the leaderboard, privacy and an FAQ. It's plain HTML, CSS and JavaScript, with no build step and no external libraries, fonts or trackers.

Gradle doesn't build this folder, and nothing in the Android app uses it.

| File | What it does |
|---|---|
| `index.html` | The page itself |
| `styles.css` | The look: dark background, red accents, layouts for phones and desktops |
| `app.js` | The phone menu, the download buttons, and the leaderboard |
| `config.js` | **The settings**: the download link and the leaderboard API |
| `assets/logo.png` | The RunZ logo (from the app's home screen cover) |
| `assets/icon.png` | The browser tab icon (the red Z from the same cover) |

## Preview

Open `website/index.html` in a browser. Everything works from the file, but some browsers limit `fetch` from `file://`, so to test a real leaderboard API, serve the folder instead. From the repository root, run one of these:

```
python -m http.server 8080 --directory website
npx serve website
```

Then go to http://localhost:8080 (or the address `npx serve` prints). To check the phone layout, use your browser's device mode (F12, then the phone icon).

## Settings (`config.js`)

| Setting | Empty (today) | When it's set |
|---|---|---|
| `downloadUrl` | The buttons say "Android download coming soon" and don't link anywhere | The "Download RunZ" buttons open this link |
| `leaderboardApiUrl` | "Leaderboard coming soon", with example scores that are clearly labelled as made up | The site shows the top 10 Endless scores from this API |
| `showExampleScores` | `true` shows the labelled examples, `false` shows only "Leaderboard coming soon" | Not used |

Both URLs must start with `https://`. Anything else is ignored.

The leaderboard API has to answer `GET <leaderboardApiUrl>?mode=endless&limit=10` with the same JSON as the group's server:

```json
{"entries": [{"rank": 1, "displayName": "Nickname", "score": 1234}]}
```

`score` is the Endless score: seconds survived. The API must allow the website's address with CORS (`Access-Control-Allow-Origin`). The site only shows `rank`, `displayName` (cut to 20 characters, as in the app) and `score`. It ignores any other field.

## Safety rules

- **Don't point the site at the group's current server.** It only works on the EduCloud VPN and uses plain HTTP. A public website can't reach it, and calling it would mean weakening browser security. The page's Content Security Policy only allows the leaderboard to be fetched over HTTPS.
- Everything in `config.js` is public. Never put API keys, passwords, private server addresses, GPS routes or run histories in it, or anywhere else in this folder.
- The leaderboard only ever shows public nicknames and scores.
- Nicknames are added with `textContent`, so a nickname can't inject HTML into the page.

## Placeholders

- **Download:** no public link exists yet, so the buttons say "Android download coming soon".
- **Leaderboard:** no public HTTPS API exists yet, so the board shows example scores labelled "Example runner A" to "E", with a notice that they aren't real.
- **Game modes:** Endless is described from the app's code (`chase/` and `core/GameMode.kt`). Supply Run and Safehouse are described from Ilias's game design (2 Dec 2026) and say "Coming soon": the app's Supply Run still scores metres and ends at a warehouse, and Safehouse isn't in the app yet. Update the page when the app matches.
- **Hero picture:** an illustration (red dots closing in on a white runner dot), not a screenshot of the app.
