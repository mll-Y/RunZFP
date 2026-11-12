// location/gps (owner: Anatoli): the real phone GPS as a LocationSource. Android code.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.runz.location.gps"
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
    testImplementation(libs.junit)
}
