plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.robinhil.vesprel"
    // GeckoView 162 asks for 37.2 to compile; the phone requirement stays API 37.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "io.github.robinhil.vesprel"
        minSdk = 37
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        debug {
            // Installs next to the released app, which is signed with another key.
            applicationIdSuffix = ".debug"
        }
    }

    androidResources {
        localeFilters += listOf("en", "fr")
    }

    lint {
        warningsAsErrors = true
        // Renovate follows versions; a new release must not break an unrelated build.
        disable += listOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        allWarningsAsErrors = true
    }
}

val ktlint: Configuration by configurations.creating

dependencies {
    implementation(libs.geckoview)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)

    ktlint(libs.ktlint.cli) {
        attributes {
            attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
        }
    }
}

fun registerKtlint(name: String, text: String, vararg options: String) =
    tasks.register<JavaExec>(name) {
        group = "verification"
        description = text
        classpath = ktlint
        mainClass = "com.pinterest.ktlint.Main"
        workingDir = rootDir
        args(*options, "**/src/**/*.kt", "**/*.kts", "!**/build/**")
    }

registerKtlint("ktlintCheck", "Checks the Kotlin code style.")
registerKtlint("ktlintFormat", "Fixes the Kotlin code style.", "--format")
