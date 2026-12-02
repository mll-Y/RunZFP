# DPIA

A DPIA (data protection impact assessment) is a written check of the app's privacy risks, done before people use it. Owner: Ilias.

It sits next to the code on purpose. When a pull request changes what data the app keeps or sends, it can update this file too, and Ilias reviews it.

## Do we need one

The Dutch regulator, the Autoriteit Persoonsgegevens (AP), lists the processing that always needs a DPIA. Item 12 on that list is "Grootschalige verwerking en/of stelselmatige monitoring van locatiegegevens" (large-scale processing or systematic monitoring of location data). Source: [Besluit lijst verwerkingen DPIA verplicht](https://wetten.overheid.nl/BWBR0042812/2019-11-27).

Our research (finding P8) says it isn't required for a student prototype tested by a few people, and that it comes first if the app is ever published for anyone to download. Whether RunZ is "large-scale" is a judgement call.

If the school gives us a DPIA template, use its headings. The four parts below are what the GDPR asks a DPIA to contain (Article 35(7)).

## 1. What the app does with personal data, and why

Which data, where it comes from, where it goes, how long it's kept, and who can see it.

From the code so far (check each one):

- GPS positions are kept in memory during a run only. The route on the map is gone at Reset (`RunSnapshot.route` in `app/.../run/RunController.kt`).
- Once a run has started, and only when the runner has allowed the map, the app reads where the phone last knew it was (`lastKnownSpot` in `app/.../run/StartSpot.kt`), so the map's first view is on the runner. It isn't counted or kept, and the place itself isn't sent, but the map asks OpenFreeMap for the tiles around it, so OpenFreeMap sees that area.
- Tracking ends with the run, because `RunService` ends itself at Stop (NFR-05).
- What's kept after a run is a `RunSummary` (`core/.../RunRepository.kt`), with no route in it. It is kept in memory on the phone and sent to Divs's server only when the runner opts in to run history (`ConsentAwareRunRepository`): `runId`, `startedAt`, `durationSeconds`, `distanceMeters`, `avgPaceSecondsPerKm` and `clientAppVersion`.
- The display name, if the runner sets one in Settings, is kept on the phone (`DisplayNameStore` in `app/`, the app's private settings file, no backups). When the runner taps "share run data" on a run's summary, it's sent to Divs's leaderboard with that run's score and game mode, and nothing else (`ScoreSender`, `HttpLeaderboard` in `data/`). Without a name, or without that tap, nothing is sent (since 2 Dec 2026; before, every run's score was sent when the run ended).
- Since 2 Dec 2026 each install has its own reference on Divs's server (`InstallRef` in `data/`), sent as `X-User-Ref` with the runner's scores and run summaries. It's a random ID (a UUID), not made from anything on the phone, but it stays the same, so on the server it ties one install's scores and summaries together: a pseudonymous identifier. It's made the first time a score or a summary is sent, so only after the runner chose a nickname and tapped "share run data", or opted in to run history. It's kept in the app's private settings file (no backups); a reinstall makes a new one. Reading a leaderboard sends no reference. Before, every phone sent the same `demo-device-001`, and the server took all phones for one player.
- Since 1 Dec 2026 every request to Divs's server goes through Cloudflare Access (`https://runz-api.runz.site`). Cloudflare sees the phone's IP address and the requests (the run summary or the nickname and score), on their way to the server.
- Map tile requests go to OpenFreeMap only when the runner opts in to map use. They show OpenFreeMap the phone's IP address and the area on screen (`docs/decisions.md`, "The map").

## 2. Is all of it needed

For each piece of data: why the game needs it, and whether less would do.

## 3. The risks for the runner

What could go wrong for the runner, how likely it is, and how bad it would be.

## 4. What we do about each risk

Each measure, and where it is in the code, so a reviewer can check it.

Already in the code (check each one):

- A run summary has no field that could hold positions (`data/src/test/.../privacy/RunSummaryHasNoRouteTest.kt`).
- `ConsentAwareRunRepository` gates summary saves and reads on the runner's history choice. Turning that choice off deletes summaries known to the current repository instance. Since 2 Dec 2026 each install has its own reference on the server (`InstallRef` in `data/`), so the server can tell one install's records from another's; listing and deleting all of them from the app, and deletion across reinstalls, remain open before release.
- `PreferencesConsentStore` saves only yes/no choices. The birth date is checked on the phone and discarded.
- `ConsentAwareRunRepository` gates summary saves and reads on the runner's history choice. Turning that choice off deletes summaries known to the current repository instance. Since 2 Dec 2026 each install has its own reference on the server (`InstallRef` in `data/`), so the server can tell one install's records from another's; listing and deleting all of them from the app, and deletion across reinstalls, remain open before release.
- `PreferencesConsentStore` saves only yes/no choices. The birth date is checked on the phone and discarded.
- The app's data is never backed up or copied to a new phone (`docs/decisions.md`, "No backups").
- MapLibre, the map library, sends no usage data, and the Wi-Fi permission it asks for is removed (`docs/decisions.md`, "The map").
