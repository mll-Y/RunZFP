// ui (owner: Berk): the screens and the theme, in Jetpack Compose (Android's toolkit for building screens in Kotlin).
// Screens get their data and button actions as parameters; the app module connects them to the run.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.runz.ui"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(libs.versions.java.get())
        targetCompatibility = JavaVersion.toVersion(libs.versions.java.get())
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    api(project(":core"))
    api(project(":privacy"))
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.foundation)
    api(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.compose.ui.tooling.preview)
    // Shows @Preview screens in the IDE (IntelliJ needs the "Android Design Tools" plugin).
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
