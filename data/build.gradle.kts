// data (owner: Divs): where run summaries are kept, and later the API client. Android code,
// so a phone database can be added here.
import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
}

/**
 * Divs's Cloudflare Access token for the server (1 Dec 2026). It's a secret, so it's never in the repo: it's read from
 * local.properties, then ~/.gradle/gradle.properties, then the environment. Without it the app still builds and the
 * tests run; the server then says no.
 */
fun secret(key: String, env: String): String {
    val localFile = rootProject.file("local.properties")
    val local = if (localFile.isFile) Properties().apply { localFile.inputStream().use { load(it) } }.getProperty(key) else null
    return local ?: providers.gradleProperty(key).orNull ?: providers.environmentVariable(env).orNull ?: ""
}

android {
    namespace = "com.runz.data"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
        buildConfigField("String", "CF_ACCESS_CLIENT_ID", "\"${secret("runz.cfAccessClientId", "RUNZ_CF_ACCESS_CLIENT_ID")}\"")
        buildConfigField("String", "CF_ACCESS_CLIENT_SECRET", "\"${secret("runz.cfAccessClientSecret", "RUNZ_CF_ACCESS_CLIENT_SECRET")}\"")
    }

    buildFeatures {
        buildConfig = true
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
