export ANDROID_HOME := env("ANDROID_HOME", "/opt/homebrew/share/android-commandlinetools")

res := "app/src/main/res/drawable-xxxhdpi"

[private]
default:
    @just --list

# Install the debug build on the connected phone and open it
dev:
    ./gradlew --quiet installDebug
    "$ANDROID_HOME/platform-tools/adb" shell am start -n io.github.robinhil.vesprel.debug/io.github.robinhil.vesprel.MainActivity

# Everything CI checks: format, lint, types, tests, build
check:
    ./gradlew --quiet ktlintCheck lintDebug testDebugUnitTest assembleRelease

# Fix formatting
fix:
    ./gradlew --quiet ktlintFormat

test:
    ./gradlew --quiet testDebugUnitTest

# Build the release APK (unsigned)
build:
    ./gradlew --quiet assembleRelease

clean:
    ./gradlew --quiet clean

# Regenerate the app icons from assets/brand (needs rsvg-convert)
brand:
    rsvg-convert -w 288 -h 288 --page-width 432 --page-height 432 --left 72 --top 72 assets/brand/logo.svg -o {{ res }}/ic_launcher_foreground.png
    rsvg-convert -w 288 -h 288 --page-width 432 --page-height 432 --left 72 --top 72 assets/brand/logo-mono.svg -o {{ res }}/ic_launcher_monochrome.png
    rsvg-convert -w 640 -h 640 assets/brand/logo.svg -o {{ res }}/logo.png
