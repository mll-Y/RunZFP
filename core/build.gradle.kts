// core: the shared data types and interfaces. Plain Kotlin with no Android code,
// so every module (and every laptop test) can use it.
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
    // "api": modules that use core also see Flow, because LocationSource uses it.
    api(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
}
