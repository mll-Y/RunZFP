# privacy

Consent: what the runner agreed to. Plain Kotlin, so its tests run on any laptop in seconds. Owner: Ilias.

Ilias's documents are in [`docs/privacy/`](../docs/privacy/): the DPIA and the consent text. Ilias reviews any change in a folder called `privacy` (`.github/CODEOWNERS`). GitHub doesn't ask him by itself on our plan, so add him as a reviewer on the pull request.

| File | What it does |
|---|---|
| [`Consent.kt`](src/main/kotlin/com/runz/privacy/Consent.kt) | `Consent` (age confirmation, in-run location, run history and OpenFreeMap choices) and `ConsentStore` |
| [`InMemoryConsentStore.kt`](src/main/kotlin/com/runz/privacy/InMemoryConsentStore.kt) | A fake `ConsentStore` for tests |
| [`ConsentStartsEmptyTest.kt`](src/test/kotlin/com/runz/privacy/ConsentStartsEmptyTest.kt) | One example test: nothing is agreed before the runner chooses, and a withdrawal is saved |

## Who does what for consent

Consent touches four folders. The rules are Ilias's, and the other three parts follow them.

| Part | Who | Where |
|---|---|---|
| The rules, the age check, the consent text and the DPIA | Ilias | `privacy/`, `docs/privacy/` |
| The screens: where the runner gives consent, and the switch to withdraw it | Berk | `ui/` (`SettingsScreen.kt`) |
| Keeping consent on the phone: the real `ConsentStore` | Divs | `data/` |
| No run without consent, and tracking stops as soon as consent is withdrawn | Raf | `app/` (`RunController`, `RunService`) |

The app uses `PreferencesConsentStore` in `data/` for on-device choices. `RunZApp` gates starting a run, `RunSession` stops an active run when age or location consent is withdrawn, and `ConsentAwareRunRepository` saves or sends summaries only when history is opted in. Withdrawing history requests deletion of saved summaries.

Older comments call Ilias "Ellia". To find all of Ilias's places, search for both names:

```
grep -rnE "TODO\([^)]*(Ilias|Ellia)" --include='*.kt' --include='*.xml' .
```

Run only these tests:

```
./gradlew :privacy:test
```
