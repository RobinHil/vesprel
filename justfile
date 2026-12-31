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

# Regenerate the app icons and the splash logo from assets/brand (needs rsvg-convert)
brand:
    rsvg-convert -w 288 -h 288 --page-width 432 --page-height 432 --left 72 --top 72 assets/brand/logo.svg -o {{ res }}/ic_launcher_foreground.png
    rsvg-convert -w 288 -h 288 --page-width 432 --page-height 432 --left 72 --top 72 assets/brand/logo-mono.svg -o {{ res }}/ic_launcher_monochrome.png
    # The message screens show the logo 72dp wide.
    rsvg-convert -w 288 -h 288 assets/brand/logo.svg -o {{ res }}/message_logo.png
    # The splash draws 288dp and shows the logo 160dp wide, whatever the theme.
    rsvg-convert -w 640 -h 640 --page-width 1152 --page-height 1152 --left 256 --top 256 assets/brand/logo.svg -o {{ res }}/splash_logo.png
