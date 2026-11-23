// data (owner: Divs): where run summaries are kept, and later the API client. Android code,
// so a phone database can be added here.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.runz.data"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(libs.versions.java.get())
        targetCompatibility = JavaVersion.toVersion(libs.versions.java.get())
    }
}

dependencies {
    api(project(":core"))
    api(project(":privacy"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
