// chase (owner: Denzel): the zombie chase. Plain Kotlin with no Android code, so it can be tested on a laptop.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.toVersion(libs.versions.java.get())
    targetCompatibility = JavaVersion.toVersion(libs.versions.java.get())
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.fromTarget(libs.versions.java.get())) }
}

dependencies {
    api(project(":core"))
    testImplementation(libs.junit)
    // Recorded routes for trace tests (GpxReader, SampleRoutes, GpxPlaybackSource).
    testImplementation(project(":location:gpx"))
}
