# Working together on the RunZ app

These are the rules we agreed for this repository. They keep `main` working, so we always have a version to demo.

## How a card goes from start to `main`

1. Make a branch for the card.
2. Work in your own folder and run `./gradlew test` (on Windows `gradlew.bat test`).
3. Push the branch and open a pull request.
4. GitHub runs the tests and asks the folder's owner to review.
5. After one approval and green tests, squash and merge, then delete the branch.

A branch is a separate line of work, so your changes don't touch `main` until they are merged. A pull request is a request to merge your branch into `main`. The others can read and comment on the change there before it goes in.

## Branches

Make one branch for each card on the board. Name it `name/what`, for example `denzel/zombie-speed` or `rafiq/run-service`.

```
git switch main
git pull
git switch -c denzel/zombie-speed
```

Merge it within a few days. Then delete the branch and make a new one for your next card.

## The rules

1. `main` always builds and its tests pass. Nobody pushes to `main` directly. GitHub can't block it for us (branch protection needs GitHub Pro on a private repository), so this is an agreement, not a lock.
2. Every change goes in through a pull request with one approval.
3. The owner of the folder you changed reviews it. GitHub asks them automatically, using the file `.github/CODEOWNERS`.
4. A change to `core/` needs Raf and the owner who implements that interface (see the table below). Other reviews don't go through Raf.
5. Every pull request runs `./gradlew test` on GitHub. If it fails, the change isn't merged.
6. Stay in your own folder. If you change someone else's folder, they review it.
7. Before you start work, update your branch from `main` with `git pull origin main`. If your pull request has a conflict (your branch and `main` changed the same lines), you fix it.
8. We squash when merging, so each card becomes one commit on `main`. The message says what changed plus the requirement ID, for example "Zombie speeds up when far behind (FR-04)".
9. Never commit `local.properties`, signing keys, API keys or build output. Never commit a group member's real run as a test route either. Use made-up routes, because our project plan says GPS routes are never stored or uploaded.
10. Only Raf changes the Gradle, AGP or Kotlin versions in `gradle/libs.versions.toml`. AGP is the Android Gradle plugin. IntelliJ IDEA supports it only up to 9.3.1, so if IntelliJ offers an upgrade, say no.
11. We tag the end of each sprint, for example `sprint-1`, so there's always a working version to demo.

## Who reviews what

The owners of each folder are in `README.md` ("Who owns which folder") and in `.github/CODEOWNERS`.

For `core/`, each interface also goes to the owner who implements it:

| File in `core/` | Interface | Reviewed by |
|---|---|---|
| `LocationSource.kt` | `LocationSource` | Raf and Anatoli |
| `ChaseEngine.kt` | `ChaseEngine` | Raf and Denzel |
| `RunRepository.kt` | `RunRepository` | Raf and Divs |
| `RunState.kt`, `Geo.kt` | none | Raf |

GitHub asks both people, but it counts one approval as enough. Wait for both before you merge.

## Tagging a sprint

A tag is a fixed name for one commit. At the end of a sprint, on an up-to-date `main`:

```
git tag sprint-1
git push origin sprint-1
```
