# Decisions

Why the app's versions, its oldest Android version and its package name are what they are.

## Versions

Every version number is in `gradle/libs.versions.toml`, except Gradle's own, which is in `gradle/wrapper/gradle-wrapper.properties` together with its checksum.

| What | Version | Why |
|---|---|---|
| Android Gradle plugin (AGP: Google's Android build tools for Gradle) | 9.3.1 | IntelliJ IDEA 2026.3's Android plugin "contains updates from Android Studio Quail 2" (JetBrains Marketplace), and Android Studio Quail 2 supports AGP 7.1 to 9.3 (Google). Kotlin 2.4.21 fully supports AGP up to 9.3.1 |
| Kotlin | 2.4.21 | The newest Kotlin whose support table covers AGP 9.3 |
| Gradle | 9.5.1 | AGP 9.3 needs Gradle 9.5.0 or newer. Kotlin 2.4.21 fully supports Gradle up to 9.7.0 |
| compileSdk and targetSdk | 36 | Android 36 is installed on Rafiq's Mac |
| minSdk (oldest Android version the app runs on) | 26 (Android 8.0) | About 99% of active Android phones, and the lowest version that needs no extra code. See "The oldest Android version" below |
| Java | 17 | The oldest Java that AGP 9.3 accepts, so any newer Java can build it |
| Compose BOM, core-ktx, lifecycle | 2026.06.01, 1.18.0, 2.10.0 | The newest versions that still build against Android 36. Compose 1.12, core 1.19 and lifecycle 2.11 need Android 37, so don't upgrade them without also moving to compileSdk 37 |


## The oldest Android version (minSdk 26)

Set on 10 Nov 2026 from the market figures below. Rafiq leads software and can change it. "Phones covered" is the share of Android phones running that version or newer.

| Oldest version | Phones covered, worldwide (Google, Oct 2026) | Phones covered, Netherlands (StatCounter, Oct 2026) | What changes in the code |
|---|---|---|---|
| Android 7.0 (API 24) | 99.4% | 99.7% | Needs extra setup (desugaring) to use `java.time`, which `GpxReader` uses |
| **Android 8.0 (API 26)** | **99.0%** | **99.4%** | **Nothing extra: `java.time` and notification channels are built in** |
| Android 9 (API 28) | 97.0% | 98.5% | Nothing saved compared with 26 |
| Android 10 (API 29) | 93.9% | 97.2% | Saves one version check in `RunService`, but leaves out about 1 in 16 phones worldwide |
| Android 11 (API 30) | 88.2% | 94.4% | Leaves out about 1 in 8 phones worldwide |

- Below 26 isn't worth it: it adds about 0.4% of phones and needs extra setup.
- Above 26 saves no real work: AndroidX (`ServiceCompat`, `NotificationCompat`) already handles the differences between Android 8 and 10. Raising it to 29 would only drop about 5% of phones worldwide.
- The libraries allow it. Our AndroidX libraries need 23 or newer. New AndroidX releases need 24 or newer ("AndroidX libraries have the default minSdk of 24"). Google's location library (`play-services-location` 21.4.0) needs 23.
- Google's figures are phones that used the Play Store recently (the file Android Studio uses). StatCounter counts web traffic, not phones. Neither one is split by age, so they don't show how young runners differ (NFR-08).
- To test on the older versions, the group needs a phone or emulator with Android 8 or 9. Nobody has checked yet whether the group has one.

## Package name

The package name and app ID are `com.runz`, set by Rafiq on 10 Nov 2026. That day no app on Google Play used it (its Play Store page didn't exist). Each module adds its own name: `com.runz.core`, `com.runz.chase`, `com.runz.location.gpx`, and so on. The name can still change, but the app ID can't once the app is on Google Play. To change it, edit `namespace` and `applicationId` in `app/build.gradle.kts`, the `namespace` lines in the other modules, the `package` lines, and the folders under `src/*/kotlin/com/runz/`.
