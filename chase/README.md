# chase

The chase: where the zombies are and how they move toward the runner. It implements `ChaseEngine` from [`core/`](../core/). Plain Kotlin, so its tests run on any laptop in seconds. Owner: Denzel.

| File | What it does |
|---|---|
| [`ZombieChaseEngine.kt`](src/main/kotlin/com/runz/chase/ZombieChaseEngine.kt) | The real chase: Denzel's AI and Endless, Distance and Supply Run modes, ported from his prototype's `ChaseManager`. Spawning, speeds, catches and lives, objectives, safe limits, and what the run's state shows |
| [`ZombieAgent.kt`](src/main/kotlin/com/runz/chase/ZombieAgent.kt) | One zombie: Idle, Aggro, Search and Retreat, with a one-line `why` for each decision (FR-08) |
| [`PathPredictor.kt`](src/main/kotlin/com/runz/chase/PathPredictor.kt), [`TacticBandit.kt`](src/main/kotlin/com/runz/chase/TacticBandit.kt), [`QPolicy.kt`](src/main/kotlin/com/runz/chase/QPolicy.kt) | The AI: where the runner is likely to go, which tactic works on this runner, and the trained Q-table (a copy of the prototype's `qtable.json` is in `src/main/resources`) |
| [`ChaseModel.kt`](src/main/kotlin/com/runz/chase/ChaseModel.kt), [`ChaseModelText.kt`](src/main/kotlin/com/runz/chase/ChaseModelText.kt) | What the zombies learned (stretch by stretch during the run, since 3 Dec 2026), handed back at the end of a run, and the plain text it's kept as on the phone |
| [`ChaseTuning.kt`](src/main/kotlin/com/runz/chase/ChaseTuning.kt), [`ChaseGeo.kt`](src/main/kotlin/com/runz/chase/ChaseGeo.kt) | The prototype's numbers and geo maths, as they are |
| [`PrototypeParityTest.kt`](src/test/kotlin/com/runz/chase/PrototypeParityTest.kt) | Plays a 19-minute run through the prototype and the port with the same random numbers: they must do exactly the same. The trace comes from [`prototype/parity/make-endless-trace.js`](prototype/parity/make-endless-trace.js) |
| [`PathPredictorTest.kt`](src/test/kotlin/com/runz/chase/PathPredictorTest.kt) | The route predictor learns a run stretch by stretch: the same as the whole track at once, no gaps or jumps, and usable later in the same run |
| [`SimpleChaseEngine.kt`](src/main/kotlin/com/runz/chase/SimpleChaseEngine.kt) | The skeleton's fake chase, kept for tests: three zombies walk straight at the runner at 2 m/s. All its numbers are placeholders |
| [`SimpleChaseEngineTest.kt`](src/test/kotlin/com/runz/chase/SimpleChaseEngineTest.kt) | Tests for the fake |
| [`TracePlaybackExampleTest.kt`](src/test/kotlin/com/runz/chase/TracePlaybackExampleTest.kt) | Plays the sample route through the chase, fix by fix. An example to copy for trace tests |
| [`prototype/zombie-ai-js/`](prototype/zombie-ai-js/) | Denzel's JavaScript prototype of the chase, with its own tests: route prediction, tactics, the difficulty levels, and the Endless and Supply run modes. A reference for porting to Kotlin. Gradle doesn't build or test it. `runz-chase-engine.js` has Denzel's changes up to 3 Dec 2026 (from his `zombiesnew-gamemode.js` at the repository root), with the chase numbers the app uses |

Distance mode ends at the selected difficulty's goal (1 km Easy, 1.5 km Normal, 2 km Hard). Supply Run generates its checkpoints around the start (3 on Easy, 5 on Normal, 10 on Hard), then reveals a warehouse to reach. Both modes use the Easy, Normal and Hard chase profiles; Endless ignores difficulty.

What the real chase covers, with the requirement IDs, is in the comments at the top of `ZombieChaseEngine.kt` and `SimpleChaseEngine.kt`. After a change to the prototype's endless mode, make the trace again with `node chase/prototype/parity/make-endless-trace.js` (from the repository root) and port the change until `PrototypeParityTest` passes.

The prototype's tests run with Node.js. Run them from inside its folder, because `test-combined.js` reads `qtable.json` from the current folder (and `train-rl.js` writes it there):

```
cd chase/prototype/zombie-ai-js
node test-modes.js
node test-difficulties.js
node test-combined.js
```

Run only the Kotlin tests:

```
./gradlew :chase:test
```
