plugins {
    alias(libs.plugins.android.application)
}

// The release workflow takes the version from the tag (D012) and signs the APK
// with the keystore it is given. Without them, the release APK is unsigned.
val releaseVersion = providers.environmentVariable("VESPREL_VERSION").orNull
val releaseKeystore = providers.environmentVariable("SIGNING_KEYSTORE_FILE").orNull

// 1.2.3 gives 1002003, so a higher version always has a higher code.
fun versionCodeOf(version: String): Int {
    val number = "(0|[1-9][0-9]{0,2})"
    val match =
        requireNotNull(Regex("$number\\.$number\\.$number").matchEntire(version)) {
            "VESPREL_VERSION must be MAJOR.MINOR.PATCH, each from 0 to 999, not '$version'"
        }
    return match.groupValues.drop(1).fold(0) { code, part -> code * 1000 + part.toInt() }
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
        versionCode = releaseVersion?.let(::versionCodeOf) ?: 1
        versionName = releaseVersion ?: "0.1.0"
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storeType = "pkcs12"
                storePassword = providers.environmentVariable("SIGNING_STORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("SIGNING_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("SIGNING_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
        }
        debug {
            // Installs next to the released app, which is signed with another key.
            applicationIdSuffix = ".debug"
        }
    }

    packaging {
        // Every update downloads the whole APK, which this halves (D023).
        jniLibs.useLegacyPackaging = true
    }

    androidResources {
        localeFilters += listOf("en", "fr")
        // Lets Android's settings give Vesprel its own language.
        generateLocaleConfig = true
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
    implementation(libs.ackpine.core)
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
