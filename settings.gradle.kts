// RunZ Android project. Each folder below is a Gradle module with one owner (see README.md).
pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "RunZ"

include(":app")          // Raf: navigation, wiring, the run state machine, RunService
include(":core")         // shared data types and interfaces (plain Kotlin)
include(":map")          // Raf: the map during and after a run (MapLibre, OpenStreetMap data)
include(":location:gpx") // Anatoli: GPX route reader and playback fake (plain Kotlin)
include(":location:gps") // Anatoli: the real GPS LocationSource (Android)
include(":chase")        // Denzel: the chase (plain Kotlin)
include(":ui")           // Berk: screens and theme (Jetpack Compose)
include(":data")         // Divs: run summary storage (Android)
include(":privacy")      // Ilias: consent, what the runner agreed to (plain Kotlin)
