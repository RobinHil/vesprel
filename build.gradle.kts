buildscript {
    dependencies {
        // The Android plugin brings its own Kotlin; this pins the version of the catalog.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
}
