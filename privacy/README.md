# privacy

Consent: what the runner agreed to. Plain Kotlin, so its tests run on any laptop in seconds. Owner: Ilias.

Ilias's documents are in [`docs/privacy/`](../docs/privacy/): the DPIA and the consent text. Ilias reviews any change in a folder called `privacy` (`.github/CODEOWNERS`). GitHub doesn't ask him by itself on our plan, so add him as a reviewer on the pull request.

| File | What it does |
|---|---|
| [`Consent.kt`](src/main/kotlin/com/runz/privacy/Consent.kt) | `Consent` (the yes/no flags, which start as no) and `ConsentStore` (keeps them). A draft for Ilias to change |
| [`InMemoryConsentStore.kt`](src/main/kotlin/com/runz/privacy/InMemoryConsentStore.kt) | A fake `ConsentStore`: keeps consent in memory only, so it's gone when the app closes |
| [`ConsentStartsEmptyTest.kt`](src/test/kotlin/com/runz/privacy/ConsentStartsEmptyTest.kt) | One example test: nothing is agreed before the runner chooses, and a withdrawal is saved |

## Who does what for consent

Consent touches four folders. The rules are Ilias's, and the other three parts follow them.

| Part | Who | Where |
|---|---|---|
| The rules, the age check, the consent text and the DPIA | Ilias | `privacy/`, `docs/privacy/` |
| The screens: where the runner gives consent, and the switch to withdraw it | Berk | `ui/` (`SettingsScreen.kt`) |
| Keeping consent on the phone: the real `ConsentStore` | Divs | `data/` |
| No run without consent, and tracking stops as soon as consent is withdrawn | Raf | `app/` (`RunController`, `RunService`) |

Nothing in the app uses this module yet. Once Ilias, Raf and Divs agree on `ConsentStore`, Raf wires it in `app/.../run/RunParts.kt`.

Older comments call Ilias "Ellia". To find all of Ilias's places, search for both names:

```
grep -rnE "TODO\([^)]*(Ilias|Ellia)" --include='*.kt' --include='*.xml' .
```

Run only these tests:

```
./gradlew :privacy:test
```
