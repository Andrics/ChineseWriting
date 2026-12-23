buildscript {
    dependencies {
        // Kept conditional so that the pure Kotlin modules build with -PjvmOnly, without the Android SDK.
        // It lives here, next to the Kotlin plugin, because both must share one class loader.
        if (!providers.gradleProperty("jvmOnly").isPresent) {
            classpath(libs.android.gradle.plugin)
        }
    }
}

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
